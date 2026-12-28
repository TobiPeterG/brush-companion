package io.github.tobipeterg.brushcompanion.ble

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Raw trace of every characteristic value the app reads or receives as a
 * notification. Used by the in-app diagnostics screen and Logcat (tag BleRaw)
 * to check that the decoder is right against what the handle actually sent.
 */
object BleLog {
    data class Entry(
        val short: String,
        val name: String,
        val hex: String,
        val count: Int,
        val lastAt: Long,
    )

    private val names = mapOf(
        "2A19" to "battery",
        "2A24" to "model", "2A25" to "serial", "2A26" to "firmware",
        "2A27" to "hardware", "2A28" to "software", "2A29" to "manufacturer",
        "4010" to "handle_state", "4020" to "available_routines", "4022" to "routine_ids",
        "4040" to "motor_runtime", "4050" to "handle_time",
        "4070" to "session_id", "4080" to "brushing_mode", "4082" to "brushing_state",
        "4090" to "brushing_time", "4091" to "routine_length", "40A0" to "quadpacer_seg",
        "40B0" to "intensity", "40C0" to "easy_start",
        "40D0" to "latest_session_id", "40D2" to "session_count", "40D5" to "session_type",
        "40E0" to "active_session_id", "4100" to "session_data", "4110" to "session_action",
        "4120" to "sensor_enable", "4130" to "sensor_data",
        "4210" to "head_nfc_version", "4220" to "head_type", "4230" to "head_serial",
        "4240" to "head_date", "4280" to "head_limit", "4290" to "head_usage",
        "42B0" to "head_payload", "42C0" to "head_ring_id",
        "4310" to "error_persistent", "4320" to "error_volatile", "4420" to "settings",
    )

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries

    fun short(uuid: java.util.UUID): String =
        uuid.toString().substring(32, 36).uppercase(java.util.Locale.ROOT)

    fun note(uuid: java.util.UUID, raw: ByteArray) {
        val s = short(uuid)
        val hex = raw.joinToString(" ") { "%02X".format(java.util.Locale.ROOT, it) }
        val name = names[s] ?: "unknown"
        val now = System.currentTimeMillis()
        // Like BrushBus: notifications and the debug screen's clear() can run
        // concurrently, so the read-modify-write must be a CAS update.
        _entries.update { current ->
            val idx = current.indexOfFirst { it.short == s }
            if (idx >= 0) {
                current.toMutableList().also {
                    it[idx] = it[idx].copy(hex = hex, count = it[idx].count + 1, lastAt = now)
                }
            } else {
                current + Entry(s, name, hex, 1, now)
            }
        }
        android.util.Log.d("BleRaw", "$name [$s] $hex")
    }

    fun clear() {
        _entries.value = emptyList()
    }
}
