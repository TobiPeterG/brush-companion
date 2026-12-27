package io.github.tobipeterg.brushcompanion.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Raw GATT link to one device: connect, bond, service discovery and
 * serialised read / write / notify-subscribe. Knows nothing about the
 * Sonicare protocol; [ClassicGattProtocol] (or a future [BrushProtocol]
 * implementation) sits on top of it.
 */
class GattTransport(
    context: Context,
    private val scope: CoroutineScope,
    private val timeouts: BleTimeouts = DefaultBleTimeouts,
) {

    var onNotification: ((UUID, ByteArray) -> Unit)? = null
    var onDisconnected: (() -> Unit)? = null

    private val appContext = context.applicationContext
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    val adapter: BluetoothAdapter? = bluetoothManager.adapter

    private val opMutex = Mutex()
    private var gatt: BluetoothGatt? = null
    var deviceName: String? = null
        private set

    private var connectDeferred = CompletableDeferred<Boolean>()
    private var servicesDeferred = CompletableDeferred<Boolean>()

    private val pendingReads = ConcurrentHashMap<UUID, CompletableDeferred<ByteArray?>>()
    private val pendingWrites = ConcurrentHashMap<UUID, CompletableDeferred<Boolean>>()
    private val cccdQueue = ConcurrentLinkedQueue<CompletableDeferred<Boolean>>()

    companion object {
        private const val TAG = "GattTransport"
    }

    // ------------------------------------------------------------------ scan

    @SuppressLint("MissingPermission")
    suspend fun scan(timeoutMs: Long = timeouts.scanMs): BluetoothDevice? {
        val adapter = adapter ?: return null
        val scanner = adapter.bluetoothLeScanner ?: return null
        val found = CompletableDeferred<BluetoothDevice>()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val name = result.device.name ?: result.scanRecord?.deviceName
                val uuidMatch = result.scanRecord?.serviceUuids
                    ?.any { it.uuid in Gatt.SONICARE_SERVICE_UUIDS } == true
                if (ScanTargets.matchesName(name) || uuidMatch) {
                    if (!found.isCompleted) found.complete(result.device)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                if (!found.isCompleted) {
                    found.completeExceptionally(IllegalStateException("scan failed: $errorCode"))
                }
            }
        }
        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(Gatt.SVC_SONICARE))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(listOf(filter), settings, cb)
        return try {
            withTimeout(timeoutMs) { found.await() }
        } catch (e: TimeoutCancellationException) {
            null
        } catch (e: Exception) {
            Log.w(TAG, "scan failed", e)
            null
        } finally {
            runCatching { scanner.stopScan(cb) }
        }
    }

    // --------------------------------------------------------------- connect

    @SuppressLint("MissingPermission")
    suspend fun connect(address: String): Boolean {
        val adapter = adapter ?: return false
        val dev = adapter.getRemoteDevice(address)
        @SuppressLint("MissingPermission")
        deviceName = runCatching { dev.name }.getOrNull()
        disconnect()
        connectDeferred = CompletableDeferred()
        servicesDeferred = CompletableDeferred()
        return try {
            val g = dev.connectGatt(appContext, false, callback, BluetoothDevice.TRANSPORT_LE)
                ?: return false
            gatt = g
            val connected = withTimeout(timeouts.connectMs) { connectDeferred.await() }
            if (!connected) return false
            ensureBond(dev)
            g.discoverServices()
            val servicesOk = withTimeout(timeouts.discoverMs) { servicesDeferred.await() }
            servicesOk
        } catch (e: Exception) {
            Log.w(TAG, "connect failed", e)
            disconnect()
            false
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun ensureBond(dev: BluetoothDevice) {
        if (dev.bondState == BluetoothDevice.BOND_BONDED) return
        runCatching { dev.createBond() }
        val done = CompletableDeferred<Boolean>()
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, intent: android.content.Intent) {
                val state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)
                if (state == BluetoothDevice.BOND_BONDED) {
                    if (!done.isCompleted) done.complete(true)
                } else if (state == BluetoothDevice.BOND_NONE) {
                    if (!done.isCompleted) done.complete(false)
                }
            }
        }
        appContext.registerReceiver(
            receiver,
            android.content.IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED),
        )
        try {
            withTimeout(timeouts.bondMs) { done.await() }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "bonding timed out")
        } finally {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        try {
            gatt?.let {
                it.disconnect()
                it.close()
            }
        } catch (e: Exception) {
            Log.w(TAG, "disconnect", e)
        }
        gatt = null
        pendingReads.values.forEach { it.cancel() }
        pendingWrites.values.forEach { it.cancel() }
        cccdQueue.forEach { it.cancel() }
        pendingReads.clear()
        pendingWrites.clear()
        cccdQueue.clear()
        connectDeferred = CompletableDeferred()
        servicesDeferred = CompletableDeferred()
    }

    // ------------------------------------------------------------------ GATT

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            scope.launch {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    Log.i(TAG, "connected (status $status)")
                    if (!connectDeferred.isCompleted) {
                        connectDeferred.complete(status == BluetoothGatt.GATT_SUCCESS)
                    }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    Log.i(TAG, "disconnected (status $status)")
                    if (!connectDeferred.isCompleted) connectDeferred.complete(false)
                    onDisconnected?.invoke()
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            scope.launch {
                if (!servicesDeferred.isCompleted) {
                    servicesDeferred.complete(status == BluetoothGatt.GATT_SUCCESS)
                }
            }
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            val d = pendingReads.remove(characteristic.uuid) ?: return
            if (status == BluetoothGatt.GATT_SUCCESS) d.complete(value) else d.complete(null)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: ByteArray(0)
            val d = pendingReads.remove(characteristic.uuid) ?: return
            if (status == BluetoothGatt.GATT_SUCCESS) d.complete(value) else d.complete(null)
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            val d = pendingWrites.remove(characteristic.uuid) ?: return
            d.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onDescriptorWrite(
            g: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            val d = cccdQueue.poll() ?: return
            d.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            onNotification?.invoke(characteristic.uuid, value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: return
            onNotification?.invoke(characteristic.uuid, value)
        }
    }

    // -------------------------------------------------------------- GATT I/O

    @SuppressLint("MissingPermission")
    suspend fun read(uuid: UUID, timeoutMs: Long = timeouts.readMs): ByteArray? =
        opMutex.withLock {
            val g = gatt ?: return null
            val ch = findChar(uuid) ?: return null
            val d = CompletableDeferred<ByteArray?>()
            pendingReads[uuid] = d
            try {
                @Suppress("DEPRECATION")
                val started = g.readCharacteristic(ch)
                if (!started) {
                    pendingReads.remove(uuid)
                    return null
                }
                withTimeout(timeoutMs) { d.await() }
            } catch (e: TimeoutCancellationException) {
                pendingReads.remove(uuid)
                Log.d(TAG, "read timeout $uuid")
                null
            } catch (e: Exception) {
                pendingReads.remove(uuid)
                null
            }
        }

    @SuppressLint("MissingPermission")
    suspend fun write(uuid: UUID, data: ByteArray, timeoutMs: Long = timeouts.writeMs): Boolean =
        opMutex.withLock {
            val g = gatt ?: return false
            val ch = findChar(uuid) ?: return false
            val d = CompletableDeferred<Boolean>()
            pendingWrites[uuid] = d
            val started = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    g.writeCharacteristic(ch, data, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) ==
                        android.bluetooth.BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    ch.value = data
                    @Suppress("DEPRECATION")
                    g.writeCharacteristic(ch)
                }
            } catch (e: Exception) {
                false
            }
            if (!started) {
                pendingWrites.remove(uuid)
                return false
            }
            try {
                withTimeout(timeoutMs) { d.await() }
            } catch (e: TimeoutCancellationException) {
                pendingWrites.remove(uuid)
                false
            }
        }

    @SuppressLint("MissingPermission")
    suspend fun enableNotifications(uuid: UUID, timeoutMs: Long = timeouts.cccdMs): Boolean =
        opMutex.withLock {
            val g = gatt ?: return false
            val ch = findChar(uuid) ?: return false
            val d = CompletableDeferred<Boolean>()
            cccdQueue.add(d)
            try {
                g.setCharacteristicNotification(ch, true)
                val desc = ch.getDescriptor(Gatt.CCCD) ?: run {
                    cccdQueue.remove(d)
                    return false
                }
                val value = if (ch.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) {
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                } else {
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                }
                val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    g.writeDescriptor(desc, value) == android.bluetooth.BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    desc.value = value
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(desc)
                }
                if (!started) {
                    cccdQueue.remove(d)
                    return false
                }
                withTimeout(timeoutMs) { d.await() }
            } catch (e: TimeoutCancellationException) {
                cccdQueue.remove(d)
                false
            } catch (e: Exception) {
                cccdQueue.remove(d)
                false
            }
        }

    private fun findChar(uuid: UUID): BluetoothGattCharacteristic? {
        val g = gatt ?: return null
        for (svc in g.services ?: return null) {
            svc.getCharacteristic(uuid)?.let { return it }
        }
        return null
    }
}
