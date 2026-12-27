package io.github.tobipeterg.brushcompanion.ble

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

/** Connection state of the BLE link. */
data class LinkState(
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val deviceName: String? = null,
)

/** Identity of the handle from the device information service. */
data class DeviceInfo(
    val model: String? = null,
    val serial: String? = null,
    val firmware: String? = null,
    val hardware: String? = null,
    val software: String? = null,
    val manufacturer: String? = null,
)

/** Live brushing state from the Sonicare / Routine service. */
data class BrushingInfo(
    val handleState: String? = null,
    val brushingState: String? = null,
    val mode: String? = null,
    val intensity: String? = null,
    val brushingTime: Int? = null,
    val routineLength: Int? = null,
    val quadPacerSegment: Int? = null,
    val easyStartStage: Int? = null,
    val battery: Int? = null,
)

/** Persistent counters and session bookkeeping from the storage service. */
data class Counters(
    val motorRuntime: Long? = null,
    val handleTime: Long? = null,
    val sessionCount: Int? = null,
    val latestSessionId: Int? = null,
    val sessionId: Int? = null,
    val availableRoutineIds: String? = null,
)

/** The brush head currently on the handle. */
data class HeadInfo(
    val serial: String? = null,
    val type: String? = null,
    val date: String? = null,
    val limit: Int? = null,
    val usage: Int? = null,
    val ringId: Int? = null,
    val nfcVersion: Int? = null,
    val payload: String? = null,
    val wear: Float? = null,
    val sessionsLeft: Int? = null,
)

/** Live sensor frames (pressure, temperature, IMU). */
data class LiveMetrics(
    val pressure: Int? = null,
    val pressureAlarm: String? = null,
    val pressureSecondsCurrent: Double = 0.0,
    val temperature: Float? = null,
    val accelX: Int? = null,
    val accelY: Int? = null,
    val accelZ: Int? = null,
    val gyroX: Int? = null,
    val gyroY: Int? = null,
    val gyroZ: Int? = null,
    val accelMagnitude: Float? = null,
    val gyroMagnitude: Float? = null,
    val restAccelMagnitude: Float? = null,
    val gyroActive: Boolean = false,
)

/** Diagnostics: error registers and the settings bitmask. */
data class Diagnostics(
    val errorPersistent: Long? = null,
    val errorVolatile: Long? = null,
    val settingsBitmask: Long? = null,
)

/** Live view of the toothbrush as reported over the protocol. */
data class BrushState(
    val link: LinkState = LinkState(),
    val device: DeviceInfo = DeviceInfo(),
    val brushing: BrushingInfo = BrushingInfo(),
    val counters: Counters = Counters(),
    val head: HeadInfo = HeadInfo(),
    val live: LiveMetrics = LiveMetrics(),
    val diagnostics: Diagnostics = Diagnostics(),
    val lastUpdate: Long = 0L,
) {
    // Convenience accessors so call sites can read the grouped state flat.

    val connected: Boolean get() = link.connected
    val connecting: Boolean get() = link.connecting
    val deviceName: String? get() = link.deviceName

    val model: String? get() = device.model
    val serial: String? get() = device.serial
    val firmware: String? get() = device.firmware
    val hardware: String? get() = device.hardware
    val software: String? get() = device.software
    val manufacturer: String? get() = device.manufacturer

    val handleState: String? get() = brushing.handleState
    val brushingState: String? get() = brushing.brushingState
    val mode: String? get() = brushing.mode
    val intensity: String? get() = brushing.intensity
    val brushingTime: Int? get() = brushing.brushingTime
    val routineLength: Int? get() = brushing.routineLength
    val quadPacerSegment: Int? get() = brushing.quadPacerSegment
    val easyStartStage: Int? get() = brushing.easyStartStage
    val battery: Int? get() = brushing.battery

    val motorRuntime: Long? get() = counters.motorRuntime
    val handleTime: Long? get() = counters.handleTime
    val sessionCount: Int? get() = counters.sessionCount
    val latestSessionId: Int? get() = counters.latestSessionId
    val sessionId: Int? get() = counters.sessionId
    val availableRoutineIds: String? get() = counters.availableRoutineIds

    val brushHeadSerial: String? get() = head.serial
    val brushHeadType: String? get() = head.type
    val brushHeadDate: String? get() = head.date
    val brushHeadLimit: Int? get() = head.limit
    val brushHeadUsage: Int? get() = head.usage
    val brushHeadRingId: Int? get() = head.ringId
    val brushHeadNfcVersion: Int? get() = head.nfcVersion
    val brushHeadPayload: String? get() = head.payload
    val brushHeadWear: Float? get() = head.wear
    val brushHeadSessionsLeft: Int? get() = head.sessionsLeft

    val pressure: Int? get() = live.pressure
    val pressureAlarm: String? get() = live.pressureAlarm
    val pressureSecondsCurrent: Double get() = live.pressureSecondsCurrent
    val temperature: Float? get() = live.temperature
    val accelX: Int? get() = live.accelX
    val accelY: Int? get() = live.accelY
    val accelZ: Int? get() = live.accelZ
    val gyroX: Int? get() = live.gyroX
    val gyroY: Int? get() = live.gyroY
    val gyroZ: Int? get() = live.gyroZ
    val accelMagnitude: Float? get() = live.accelMagnitude
    val gyroMagnitude: Float? get() = live.gyroMagnitude
    val restAccelMagnitude: Float? get() = live.restAccelMagnitude
    val gyroActive: Boolean get() = live.gyroActive

    val errorPersistent: Long? get() = diagnostics.errorPersistent
    val errorVolatile: Long? get() = diagnostics.errorVolatile
    val settingsBitmask: Long? get() = diagnostics.settingsBitmask

    val isBrushing: Boolean
        get() = brushingState == "on" || (brushingState == null && handleState == "run")

    /**
     * Same device data with the link marked as gone. Used when the connection
     * drops or the app restarts: the last known model, counters, selected mode
     * etc. stay visible, while live-only fields (a running brushing session,
     * pressure, IMU) are dropped because they would be wrong afterwards.
     */
    fun asDisconnected(): BrushState = copy(
        link = link.copy(connected = false, connecting = false),
        brushing = if (isBrushing) brushing.copy(handleState = null, brushingState = null, brushingTime = null) else brushing,
        live = live.copy(
            pressure = null,
            pressureAlarm = null,
            pressureSecondsCurrent = 0.0,
            accelX = null, accelY = null, accelZ = null,
            gyroX = null, gyroY = null, gyroZ = null,
            accelMagnitude = null, gyroMagnitude = null, restAccelMagnitude = null,
            gyroActive = false,
        ),
    )
}

private fun JSONObject.optStr(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key)

private fun JSONObject.optIntOrNull(key: String): Int? =
    if (!has(key) || isNull(key)) null else optInt(key)

private fun JSONObject.optLongOrNull(key: String): Long? =
    if (!has(key) || isNull(key)) null else optLong(key)

private fun JSONObject.optDoubleOrNull(key: String): Double? =
    if (!has(key) || isNull(key)) null else optDouble(key)

/**
 * JSON form of the last known device state. The live values (model, firmware,
 * counters, selected mode, ...) only exist in memory while the service is
 * connected, so the app stores this snapshot to keep showing them on the
 * home screen after the process was closed. The link state is not part of
 * it: a restored snapshot is always disconnected.
 */
fun BrushState.toSnapshotJson(): String = JSONObject().apply {
    put("version", 1)
    put("device", JSONObject().apply {
        device.model?.let { put("model", it) }
        device.serial?.let { put("serial", it) }
        device.firmware?.let { put("firmware", it) }
        device.hardware?.let { put("hardware", it) }
        device.software?.let { put("software", it) }
        device.manufacturer?.let { put("manufacturer", it) }
    })
    put("brushing", JSONObject().apply {
        brushing.handleState?.let { put("handle_state", it) }
        brushing.brushingState?.let { put("brushing_state", it) }
        brushing.mode?.let { put("mode", it) }
        brushing.intensity?.let { put("intensity", it) }
        brushing.brushingTime?.let { put("brushing_time", it) }
        brushing.routineLength?.let { put("routine_length", it) }
        brushing.quadPacerSegment?.let { put("quad_pacer_segment", it) }
        brushing.easyStartStage?.let { put("easy_start_stage", it) }
        brushing.battery?.let { put("battery", it) }
    })
    put("counters", JSONObject().apply {
        counters.motorRuntime?.let { put("motor_runtime", it) }
        counters.handleTime?.let { put("handle_time", it) }
        counters.sessionCount?.let { put("session_count", it) }
        counters.latestSessionId?.let { put("latest_session_id", it) }
        counters.sessionId?.let { put("session_id", it) }
        counters.availableRoutineIds?.let { put("available_routine_ids", it) }
    })
    put("head", JSONObject().apply {
        head.serial?.let { put("serial", it) }
        head.type?.let { put("type", it) }
        head.date?.let { put("date", it) }
        head.limit?.let { put("limit", it) }
        head.usage?.let { put("usage", it) }
        head.ringId?.let { put("ring_id", it) }
        head.nfcVersion?.let { put("nfc_version", it) }
        head.payload?.let { put("payload", it) }
        head.wear?.let { put("wear", it.toDouble()) }
        head.sessionsLeft?.let { put("sessions_left", it) }
    })
    put("live", JSONObject().apply {
        live.temperature?.let { put("temperature", it.toDouble()) }
    })
    put("diagnostics", JSONObject().apply {
        diagnostics.errorPersistent?.let { put("error_persistent", it) }
        diagnostics.errorVolatile?.let { put("error_volatile", it) }
        diagnostics.settingsBitmask?.let { put("settings_bitmask", it) }
    })
}.toString()

/**
 * Parses a snapshot written by [toSnapshotJson]. Returns null for broken or
 * missing content. A restored snapshot is disconnected and never counts as
 * "currently brushing"; a handle state that only made sense while connected
 * (brushing/paused) is dropped.
 */
fun brushStateFromSnapshot(json: String): BrushState? = runCatching {
    val o = JSONObject(json)
    val d = o.optJSONObject("device") ?: JSONObject()
    val b = o.optJSONObject("brushing") ?: JSONObject()
    val c = o.optJSONObject("counters") ?: JSONObject()
    val h = o.optJSONObject("head") ?: JSONObject()
    val l = o.optJSONObject("live") ?: JSONObject()
    val g = o.optJSONObject("diagnostics") ?: JSONObject()
    val state = BrushState(
        device = DeviceInfo(
            model = d.optStr("model"),
            serial = d.optStr("serial"),
            firmware = d.optStr("firmware"),
            hardware = d.optStr("hardware"),
            software = d.optStr("software"),
            manufacturer = d.optStr("manufacturer"),
        ),
        brushing = BrushingInfo(
            handleState = b.optStr("handle_state"),
            brushingState = b.optStr("brushing_state"),
            mode = b.optStr("mode"),
            intensity = b.optStr("intensity"),
            brushingTime = b.optIntOrNull("brushing_time"),
            routineLength = b.optIntOrNull("routine_length"),
            quadPacerSegment = b.optIntOrNull("quad_pacer_segment"),
            easyStartStage = b.optIntOrNull("easy_start_stage"),
            battery = b.optIntOrNull("battery"),
        ),
        counters = Counters(
            motorRuntime = c.optLongOrNull("motor_runtime"),
            handleTime = c.optLongOrNull("handle_time"),
            sessionCount = c.optIntOrNull("session_count"),
            latestSessionId = c.optIntOrNull("latest_session_id"),
            sessionId = c.optIntOrNull("session_id"),
            availableRoutineIds = c.optStr("available_routine_ids"),
        ),
        head = HeadInfo(
            serial = h.optStr("serial"),
            type = h.optStr("type"),
            date = h.optStr("date"),
            limit = h.optIntOrNull("limit"),
            usage = h.optIntOrNull("usage"),
            ringId = h.optIntOrNull("ring_id"),
            nfcVersion = h.optIntOrNull("nfc_version"),
            payload = h.optStr("payload"),
            wear = h.optDoubleOrNull("wear")?.toFloat(),
            sessionsLeft = h.optIntOrNull("sessions_left"),
        ),
        live = LiveMetrics(
            temperature = l.optDoubleOrNull("temperature")?.toFloat(),
        ),
        diagnostics = Diagnostics(
            errorPersistent = g.optLongOrNull("error_persistent"),
            errorVolatile = g.optLongOrNull("error_volatile"),
            settingsBitmask = g.optLongOrNull("settings_bitmask"),
        ),
    )
    state.asDisconnected()
}.getOrNull()

/** Singleton holder so Compose and the service share one state. */
object BrushBus {
    private val _state = MutableStateFlow(BrushState())
    val state: StateFlow<BrushState> = _state

    /** Called after every state change, for example to persist a snapshot. */
    var onChanged: ((BrushState) -> Unit)? = null

    /**
     * Atomically replaces the state with [transform] of the current value.
     * State updates arrive from several coroutines at once (one per BLE
     * notification), so the read-modify-write must be a CAS loop; a plain
     * "read, transform, assign" would drop concurrent field changes.
     */
    fun update(transform: (BrushState) -> BrushState) {
        _state.update { transform(it).copy(lastUpdate = System.currentTimeMillis()) }
        onChanged?.invoke(_state.value)
    }

    fun set(state: BrushState) {
        _state.value = state.copy(lastUpdate = System.currentTimeMillis())
        onChanged?.invoke(_state.value)
    }
}
