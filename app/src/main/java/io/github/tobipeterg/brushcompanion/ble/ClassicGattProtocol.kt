package io.github.tobipeterg.brushcompanion.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.util.Log
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.BrushHeadType
import io.github.tobipeterg.brushcompanion.data.sessionsLeft
import io.github.tobipeterg.brushcompanion.data.wearPercent
import io.github.tobipeterg.brushcompanion.data.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Philips Sonicare "Classic GATT" protocol (HX991W / DiamondClean 9000
 * family): reads all characteristics, streams sensor frames and transfers
 * stored session records. The raw link is handled by [GattTransport].
 */
class ClassicGattProtocol(
    context: Context,
    private val timeouts: BleTimeouts = DefaultBleTimeouts,
) : BrushProtocol {

    override var listener: BrushProtocol.Listener? = null
    override var isSessionKnown: (Int) -> Boolean = { false }

    // Notifications are parsed in order: with a plain Dispatchers.Default the
    // per-packet coroutines run in parallel and can complete out of order,
    // which reorders stored-record chunks and lets an older sensor value
    // overwrite a newer one. limitedParallelism(1) keeps them serialised.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val transport = GattTransport(context, scope, timeouts)
    private val records = StoredRecordFetcher(transport, timeouts)

    private var model: String? = null
    // Set while a stored-record transfer runs. requestNewestSession() (service
    // scope) and backfill() (UI-triggered) run on a thread pool, so the guard
    // is an atomic compare-and-set, not a plain Boolean with check-then-set.
    private val fetching = java.util.concurrent.atomic.AtomicBoolean(false)
    private var sensorStreamOn = false
    private var lastPressureFrameAt = 0L
    private var headOnLink: String? = null
    private var calibrating = false
    private val calibrationSamples = CopyOnWriteArrayList<Float>()

    companion object {
        private const val TAG = "ClassicGattProtocol"
        private const val SENSOR_MASK_ALL = 0x07 // pressure + temperature + IMU
    }

    init {
        transport.onNotification = { uuid, value -> handleNotification(uuid, value) }
        transport.onDisconnected = {
            sensorStreamOn = false
            publish { it.asDisconnected() }
        }
    }

    // ------------------------------------------------------------- BrushProtocol

    override suspend fun scan(timeoutMs: Long): BluetoothDevice? =
        transport.scan(timeoutMs)

    @SuppressLint("MissingPermission")
    override suspend fun connect(address: String): Boolean {
        publish { it.asDisconnected().copy(link = it.link.copy(connecting = true)) }
        if (!transport.connect(address)) {
            publish { it.asDisconnected() }
            return false
        }
        try {
            transport.read(Gatt.CHAR_MODEL, timeouts.readMs)?.let { model = String(it).trim() }
            subscribeNotifyChars()
            readInitial()
            readDeviceInfo()
            readCounters()
            readBrushHead()
            readDiagnostics()
            publish { it.copy(link = it.link.copy(connected = true, connecting = false, deviceName = transport.deviceName)) }
            if (BrushBus.state.value.isBrushing) startSensorStream()
            if (!BrushBus.state.value.isBrushing) {
                syncHandleClock()
                calibrateAccelAtRest()
            }
            probeBrushHeadDelayed()
            return true
        } catch (e: Exception) {
            Log.w(TAG, "connect failed", e)
            transport.disconnect()
            publish { it.asDisconnected() }
            return false
        }
    }

    override suspend fun disconnect() {
        transport.disconnect()
        publish { it.asDisconnected() }
    }

    override suspend fun requestNewestSession() {
        if (!BrushBus.state.value.connected) return
        if (!fetching.compareAndSet(false, true)) return
        try {
            val latest = readLatestSessionId() ?: return
            if (isSessionKnown(latest)) return
            fetchStoredSession(latest)?.let { listener?.onSession(it) }
            backfillLocked(latest)
        } catch (e: Exception) {
            Log.w(TAG, "stored session fetch failed", e)
        } finally {
            fetching.set(false)
        }
    }

    override suspend fun backfill(fromLatest: Int?) {
        if (!fetching.compareAndSet(false, true)) return
        try {
            backfillLocked(fromLatest)
        } finally {
            fetching.set(false)
        }
    }

    private suspend fun readLatestSessionId(): Int? {
        val raw = transport.read(Gatt.CHAR_LATEST_SESSION_ID, timeouts.readMs) ?: return null
        if (raw.size < 2) return null
        val latest = ClassicDecoder.u16(raw, 0)
        if (latest == 0 || latest == 0xFFFF) return null
        return latest
    }

    /**
     * Walk back over the handle's stored sessions and fetch up to
     * [BleTimeouts.backfillMax] that the store does not hold yet, newest first.
     * Caller must hold the fetching flag.
     */
    private suspend fun backfillLocked(fromLatest: Int?) {
        val latest = fromLatest ?: readLatestSessionId() ?: return
        val countRaw = transport.read(Gatt.CHAR_SESSION_COUNT, timeouts.readMs) ?: return
        if (countRaw.size < 2) return
        val count = ClassicDecoder.u16(countRaw, 0)
        if (count <= 0) return
        val lowest = maxOf(1, latest - count + 1)
        var fetched = 0
        var id = latest
        while (id >= lowest && fetched < timeouts.backfillMax) {
            if (!BrushBus.state.value.connected) break
            if (!isSessionKnown(id) && id != latest) {
                val session = try {
                    fetchStoredSession(id)
                } catch (e: Exception) {
                    null
                }
                if (session != null) {
                    listener?.onSession(session)
                    fetched++
                } else {
                    break // handle has nothing under this id; older ones are no better
                }
            }
            id--
        }
    }

    override suspend fun syncHandleClock() {
        val raw = transport.read(Gatt.CHAR_HANDLE_TIME, timeouts.readMs) ?: return
        if (raw.size < 4) return
        val clock = ClassicDecoder.u32(raw, 0)
        val now = System.currentTimeMillis() / 1000
        if (kotlin.math.abs(clock - now) > 120 && !BrushBus.state.value.isBrushing) {
            transport.write(Gatt.CHAR_HANDLE_TIME, ClassicDecoder.le32(now), timeouts.writeMs)
            publish { it.copy(counters = it.counters.copy(handleTime = now)) }
        }
    }

    override fun destroy() {
        scope.cancel()
        runCatching { transport.disconnect() }
        // Publish the disconnect: the service stops the client when the
        // chooser needs the brush to advertise (CompanionChooser.pause).
        // Without this the bus keeps connected=true and ScanReceiver refuses
        // every later advertisement, so the app would never reconnect.
        publish { it.asDisconnected() }
    }

    // -------------------------------------------------------------- notifications

    private fun handleNotification(uuid: UUID, value: ByteArray) {
        BleLog.note(uuid, value)
        scope.launch {
            when (uuid) {
                Gatt.CHAR_HANDLE_STATE -> byteValue(value)?.let { v ->
                    publish { it.copy(brushing = it.brushing.copy(handleState = ClassicDecoder.HANDLE_STATES[v])) }
                }
                Gatt.CHAR_BRUSHING_STATE -> byteValue(value)?.let { v ->
                    val state = ClassicDecoder.BRUSHING_STATES[v]
                    publish { it.copy(brushing = it.brushing.copy(brushingState = state)) }
                    when (state) {
                        "on" -> startSensorStream()
                        "session_complete", "session_aborted", "off" -> {
                            stopSensorStream()
                            if (state != "off") requestNewestSession()
                        }
                    }
                }
                Gatt.CHAR_BRUSHING_MODE -> modeIndex(value)?.let { idx ->
                    publish { s ->
                        s.copy(brushing = s.brushing.copy(mode = ClassicDecoder.modeForModel(s.model ?: model, idx) ?: s.mode))
                    }
                }
                Gatt.CHAR_INTENSITY -> byteValue(value)?.let { v ->
                    publish { it.copy(brushing = it.brushing.copy(intensity = ClassicDecoder.INTENSITIES[v])) }
                }
                Gatt.CHAR_BRUSHING_TIME -> u16Value(value)?.let { v ->
                    publish { it.copy(brushing = it.brushing.copy(brushingTime = v)) }
                }
                Gatt.CHAR_ROUTINE_LENGTH -> u16Value(value)?.let { v ->
                    publish { it.copy(brushing = it.brushing.copy(routineLength = v)) }
                }
                Gatt.CHAR_QUADPACER_SEGMENT -> byteValue(value)?.let { v ->
                    publish { it.copy(brushing = it.brushing.copy(quadPacerSegment = v)) }
                }
                Gatt.CHAR_SESSION_ID -> u16Value(value)?.let { v ->
                    publish { it.copy(counters = it.counters.copy(sessionId = v)) }
                }
                Gatt.CHAR_LATEST_SESSION_ID -> u16Value(value)?.let { latest ->
                    val changed = BrushBus.state.value.latestSessionId != latest
                    publish { it.copy(counters = it.counters.copy(latestSessionId = latest)) }
                    if (changed && !BrushBus.state.value.isBrushing) requestNewestSession()
                }
                Gatt.CHAR_BRUSHHEAD_SERIAL -> onBrushHeadNotification(value)
                Gatt.CHAR_SESSION_DATA -> records.onChunk(value)
                Gatt.CHAR_SESSION_ACTION -> records.onStatus(value)
                Gatt.CHAR_ACTIVE_SESSION_ID -> records.onHeader(value)
                Gatt.CHAR_SENSOR_DATA -> decodeSensor(value)
            }
        }
    }

    private fun decodeSensor(value: ByteArray) {
        ClassicDecoder.decodePressureFrame(value)?.let { f ->
            val now = System.currentTimeMillis()
            val delta = if (lastPressureFrameAt > 0) (now - lastPressureFrameAt).coerceAtMost(2000L) else 0L
            lastPressureFrameAt = now
            publish {
                val extra = if (f.alarm == "too_high") delta / 1000.0 else 0.0
                it.copy(live = it.live.copy(pressure = f.pressure, pressureAlarm = f.alarm, pressureSecondsCurrent = it.pressureSecondsCurrent + extra))
            }
            return
        }
        ClassicDecoder.decodeTemperatureFrame(value)?.let { t ->
            publish { it.copy(live = it.live.copy(temperature = t)) }
            return
        }
        ClassicDecoder.decodeGyroFrame(value)?.let { g ->
            val accelMag = g.accelMagnitude
            val gyroMag = kotlin.math.sqrt((g.gx * g.gx + g.gy * g.gy + g.gz * g.gz).toFloat())
            if (calibrating) calibrationSamples.add(accelMag)
            publish {
                it.copy(live = it.live.copy(accelX = g.ax, accelY = g.ay, accelZ = g.az, gyroX = g.gx, gyroY = g.gy, gyroZ = g.gz, accelMagnitude = accelMag, gyroMagnitude = gyroMag, gyroActive = true))
            }
        }
    }

    // --------------------------------------------------------------- subscriptions

    private suspend fun subscribeNotifyChars() {
        for (uuid in Gatt.NOTIFY_CHARS + Gatt.SESSION_NOTIFY_CHARS) {
            val ok = transport.enableNotifications(uuid, timeouts.cccdMs)
            Log.d(TAG, "subscribe $uuid -> $ok")
        }
    }

    // ---------------------------------------------------------- initial reads

    private suspend fun readInitial() {
        readByte(Gatt.CHAR_BATTERY) { s, v -> s.copy(brushing = s.brushing.copy(battery = v)) }
        readByte(Gatt.CHAR_HANDLE_STATE) { s, v ->
            s.copy(brushing = s.brushing.copy(handleState = ClassicDecoder.HANDLE_STATES[v]))
        }
        readByte(Gatt.CHAR_BRUSHING_STATE) { s, v ->
            s.copy(brushing = s.brushing.copy(brushingState = ClassicDecoder.BRUSHING_STATES[v]))
        }
        read(Gatt.CHAR_BRUSHING_MODE, ::modeIndex) { s, idx ->
            s.copy(brushing = s.brushing.copy(mode = ClassicDecoder.modeForModel(s.model ?: model, idx)))
        }
        readByte(Gatt.CHAR_INTENSITY) { s, v ->
            s.copy(brushing = s.brushing.copy(intensity = ClassicDecoder.INTENSITIES[v]))
        }
        readU16(Gatt.CHAR_ROUTINE_LENGTH) { s, v -> s.copy(brushing = s.brushing.copy(routineLength = v)) }
        readU16(Gatt.CHAR_BRUSHING_TIME) { s, v -> s.copy(brushing = s.brushing.copy(brushingTime = v)) }
        readByte(Gatt.CHAR_QUADPACER_SEGMENT) { s, v ->
            s.copy(brushing = s.brushing.copy(quadPacerSegment = v))
        }
        readByte(Gatt.CHAR_EASY_START_STAGE) { s, v ->
            s.copy(brushing = s.brushing.copy(easyStartStage = v))
        }
        read(Gatt.CHAR_AVAILABLE_ROUTINE_IDS, ::hexString) { s, hex ->
            s.copy(counters = s.counters.copy(availableRoutineIds = hex))
        }
        readU16(Gatt.CHAR_SESSION_ID) { s, v -> s.copy(counters = s.counters.copy(sessionId = v)) }
    }

    private suspend fun readDeviceInfo() {
        readString(Gatt.CHAR_MODEL) { s, v ->
            model = v
            s.copy(device = s.device.copy(model = v))
        }
        readString(Gatt.CHAR_SERIAL) { s, v -> s.copy(device = s.device.copy(serial = v)) }
        readString(Gatt.CHAR_FIRMWARE) { s, v -> s.copy(device = s.device.copy(firmware = v)) }
        readString(Gatt.CHAR_HARDWARE) { s, v -> s.copy(device = s.device.copy(hardware = v)) }
        readString(Gatt.CHAR_SOFTWARE) { s, v -> s.copy(device = s.device.copy(software = v)) }
        readString(Gatt.CHAR_MANUFACTURER) { s, v -> s.copy(device = s.device.copy(manufacturer = v)) }
    }

    private suspend fun readCounters() {
        // A value that jumped to a unix date is not a runtime (seen on some handles),
        // so such reads are dropped before publishing (decode returns null).
        read(Gatt.CHAR_MOTOR_RUNTIME, ::motorRuntimeValue) { s, v ->
            s.copy(counters = s.counters.copy(motorRuntime = v))
        }
        readU32(Gatt.CHAR_HANDLE_TIME) { s, v -> s.copy(counters = s.counters.copy(handleTime = v)) }
        readU16(Gatt.CHAR_SESSION_COUNT) { s, v -> s.copy(counters = s.counters.copy(sessionCount = v)) }
        readU16(Gatt.CHAR_LATEST_SESSION_ID) { s, v -> s.copy(counters = s.counters.copy(latestSessionId = v)) }
    }

    private suspend fun readDiagnostics() {
        readU32(Gatt.CHAR_ERROR_PERSISTENT) { s, v -> s.copy(diagnostics = s.diagnostics.copy(errorPersistent = v)) }
        readU32(Gatt.CHAR_ERROR_VOLATILE) { s, v -> s.copy(diagnostics = s.diagnostics.copy(errorVolatile = v)) }
        read(Gatt.CHAR_SETTINGS, ::settingsBitmask) { s, v ->
            s.copy(diagnostics = s.diagnostics.copy(settingsBitmask = v))
        }
    }

    // ------------------------------------------------------------ read helpers

    /**
     * Reads [uuid], decodes it with [decode] and publishes the result through
     * [apply]. Missing characteristics, timeouts and undecodable values are
     * skipped without touching the state.
     */
    private suspend fun <T> read(
        uuid: UUID,
        decode: (ByteArray) -> T?,
        apply: (BrushState, T) -> BrushState,
    ) {
        val raw = transport.read(uuid, timeouts.readMs) ?: return
        val value = decode(raw) ?: return
        publish { apply(it, value) }
    }

    private suspend fun readByte(uuid: UUID, apply: (BrushState, Int) -> BrushState) =
        read(uuid, ::byteValue, apply)

    private suspend fun readU16(uuid: UUID, apply: (BrushState, Int) -> BrushState) =
        read(uuid, ::u16Value, apply)

    private suspend fun readU32(uuid: UUID, apply: (BrushState, Long) -> BrushState) =
        read(uuid, ::u32Value, apply)

    private suspend fun readString(uuid: UUID, apply: (BrushState, String) -> BrushState) =
        read(uuid, ::trimmedString, apply)

    private fun byteValue(v: ByteArray): Int? = if (v.isNotEmpty()) v[0].toInt() and 0xFF else null
    private fun u16Value(v: ByteArray): Int? = if (v.size >= 2) ClassicDecoder.u16(v, 0) else null
    private fun u32Value(v: ByteArray): Long? = if (v.size >= 4) ClassicDecoder.u32(v, 0) else null
    private fun trimmedString(v: ByteArray): String? = String(v).trim().takeIf { it.isNotEmpty() }
    private fun motorRuntimeValue(v: ByteArray): Long? = u32Value(v)?.takeIf { it < 1_000_000_000L }
    private fun modeIndex(v: ByteArray): Int? =
        if (v.isEmpty()) null else if (v.size >= 2) ClassicDecoder.u16(v, 0) else v[0].toInt() and 0xFF
    private fun hexString(v: ByteArray): String? =
        if (v.isEmpty()) null else v.joinToString(" ") { "%02X".format(java.util.Locale.ROOT, it) }
    private fun settingsBitmask(v: ByteArray): Long? {
        if (v.isEmpty()) return null
        var bits = 0L
        for (i in 0 until minOf(4, v.size)) bits = bits or ((v[i].toLong() and 0xFF) shl (8 * i))
        return bits
    }

    // -------------------------------------------------------------- brush head

    /** Read the brush head identity and wear. Emits a [BrushHead] when a head is present. */
    private suspend fun readBrushHead() {
        val serialRaw = transport.read(Gatt.CHAR_BRUSHHEAD_SERIAL, timeouts.readMs)
        val serial = if (serialRaw != null && serialRaw.size >= 4) ClassicDecoder.formatSerial(serialRaw) else null
        val validSerial = serial?.takeIf { ClassicDecoder.isHeadSerial(it) }

        val typeCode = transport.read(Gatt.CHAR_BRUSHHEAD_TYPE, timeouts.readMs)
            ?.takeIf { it.isNotEmpty() }?.let { it[0].toInt() and 0xFF }
        val limit = transport.read(Gatt.CHAR_BRUSHHEAD_LIMIT, timeouts.readMs)
            ?.takeIf { it.size >= 2 }?.let { ClassicDecoder.u16(it, 0) }
        val usage = transport.read(Gatt.CHAR_BRUSHHEAD_USAGE, timeouts.readMs)
            ?.takeIf { it.size >= 2 }?.let { ClassicDecoder.u16(it, 0) }
        val dateText = transport.read(Gatt.CHAR_BRUSHHEAD_DATE, timeouts.readMs)
            ?.let { String(it).trim() }?.takeIf { it.isNotEmpty() }
        val ringId = transport.read(Gatt.CHAR_BRUSHHEAD_RING_ID, timeouts.readMs)
            ?.takeIf { it.size >= 2 }?.let { ClassicDecoder.u16(it, 0) }
        val nfcVersion = transport.read(Gatt.CHAR_BRUSHHEAD_NFC_VERSION, timeouts.readMs)
            ?.takeIf { it.size >= 2 }?.let { ClassicDecoder.u16(it, 0) }
        val payload = transport.read(Gatt.CHAR_BRUSHHEAD_PAYLOAD, timeouts.readMs)
            ?.let { String(it).trim() }?.takeIf { it.isNotEmpty() }

        // A bare handle answers type 0 (Clean) with limit 0 and no serial.
        val hasHead = validSerial != null && limit != null && limit > 0
        val typeName = typeCode?.let { BrushHeadType.keyForCode(it) }
            ?.takeIf { hasHead || typeCode != 0 }

        val routine = BrushBus.state.value.routineLength ?: 120
        val head = if (hasHead && usage != null) {
            HeadInfo(
                serial = validSerial,
                type = typeName,
                date = dateText,
                limit = limit,
                usage = usage,
                ringId = ringId,
                nfcVersion = nfcVersion,
                payload = payload,
                wear = wearPercent(usage, limit),
                sessionsLeft = sessionsLeft(usage, limit, routine),
            )
        } else {
            HeadInfo()
        }
        publish { it.copy(head = head) }

        if (hasHead) {
            headOnLink = validSerial
            listener?.onBrushHead(
                BrushHead(
                    serial = validSerial,
                    type = typeName,
                    usageSeconds = usage,
                    limitSeconds = limit,
                    lastSeen = System.currentTimeMillis(),
                )
            )
        } else {
            headOnLink = null
        }
    }

    private fun onBrushHeadNotification(value: ByteArray) {
        val serial = if (value.size >= 4) ClassicDecoder.formatSerial(value) else null
        val valid = serial?.takeIf { ClassicDecoder.isHeadSerial(it) }
        if (valid == null) {
            // Head removed: the handle notifies zeros.
            if (headOnLink != null) {
                headOnLink = null
                publish { it.copy(head = HeadInfo()) }
            }
            return
        }
        if (valid != headOnLink) {
            scope.launch {
                delay(timeouts.headRescanDelayMs) // let the handle finish scanning the tag
                readBrushHead()
            }
        }
    }

    /**
     * The handle scans the head's tag when it wakes; a connect can come
     * before that is done and the serial reads as zeros. Retry after the
     * configured delays.
     */
    private fun probeBrushHeadDelayed() {
        scope.launch {
            for (delayMs in timeouts.headProbeDelaysMs) {
                if (!BrushBus.state.value.connected) return@launch
                if (BrushBus.state.value.brushHeadSerial != null) return@launch
                delay(delayMs)
                if (!BrushBus.state.value.connected) return@launch
                val raw = transport.read(Gatt.CHAR_BRUSHHEAD_SERIAL, timeouts.readMs) ?: continue
                if (raw.size >= 4 && ClassicDecoder.isHeadSerial(ClassicDecoder.formatSerial(raw))) {
                    readBrushHead()
                    return@launch
                }
            }
        }
    }

    // ---------------------------------------------------------- calibration

    /**
     * Sample the accelerometer while the handle lies still: with 1 g acting
     * on it, the median magnitude is the raw value that corresponds to 1 g,
     * which tells the unit/scale of the IMU frames. Stream is switched off
     * again afterwards.
     */
    private suspend fun calibrateAccelAtRest() {
        if (!BrushBus.state.value.connected || BrushBus.state.value.isBrushing) return
        calibrationSamples.clear()
        calibrating = true
        try {
            transport.write(Gatt.CHAR_SENSOR_ENABLE, byteArrayOf(SENSOR_MASK_ALL.toByte()), timeouts.writeMs)
            transport.enableNotifications(Gatt.CHAR_SENSOR_DATA, timeouts.cccdMs)
            delay(timeouts.accelCalibrationMs)
        } finally {
            calibrating = false
            runCatching {
                transport.write(Gatt.CHAR_SENSOR_ENABLE, byteArrayOf(0x00), timeouts.writeMs)
            }
        }
        if (calibrationSamples.size >= 3) {
            val sorted = calibrationSamples.sorted()
            val median = sorted[sorted.size / 2]
            publish { it.copy(live = it.live.copy(restAccelMagnitude = median)) }
            Log.d(TAG, "accel at rest: median %.1f (%d samples)".format(java.util.Locale.ROOT, median, calibrationSamples.size))
        }
    }

    // ------------------------------------------------------------ sensor stream

    /** Enable pressure + temperature and subscribe; called when a session starts. */
    private suspend fun startSensorStream() {
        if (sensorStreamOn) return
        if (!BrushBus.state.value.connected) return
        publish { it.copy(live = it.live.copy(pressureSecondsCurrent = 0.0)) }
        val wrote = transport.write(
            Gatt.CHAR_SENSOR_ENABLE, byteArrayOf(SENSOR_MASK_ALL.toByte()), timeouts.writeMs,
        )
        val sub = transport.enableNotifications(Gatt.CHAR_SENSOR_DATA, timeouts.cccdMs)
        sensorStreamOn = true
        lastPressureFrameAt = 0L
        Log.d(TAG, "sensor stream: enable=$wrote subscribe=$sub")
    }

    private suspend fun stopSensorStream() {
        if (!sensorStreamOn) return
        sensorStreamOn = false
        runCatching { transport.write(Gatt.CHAR_SENSOR_ENABLE, byteArrayOf(0x00), timeouts.writeMs) }
        Log.d(TAG, "sensor stream stopped")
    }

    /** Fetch a stored session record from the handle. */
    private suspend fun fetchStoredSession(sessionId: Int): Session? = records.fetchStoredSession(sessionId, model)

    // --------------------------------------------------------------- helpers

    private fun publish(transform: (BrushState) -> BrushState) {
        BrushBus.update(transform)
        listener?.onStateChanged(BrushBus.state.value)
    }

}
