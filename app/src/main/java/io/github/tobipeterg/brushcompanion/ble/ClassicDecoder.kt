package io.github.tobipeterg.brushcompanion.ble

import io.github.tobipeterg.brushcompanion.data.BrushHeadType

/**
 * Decoding tables and record parsers of the classic protocol. Pure Kotlin,
 * no Android imports, so this file is directly covered by JVM unit tests.
 */
object ClassicDecoder {
    val HANDLE_STATES = mapOf(
        0 to "off", 1 to "standby", 2 to "run", 3 to "charge",
        4 to "shutdown", 6 to "validate", 7 to "background",
    )

    val BRUSHING_STATES = mapOf(
        0 to "off", 1 to "on", 2 to "pause", 3 to "session_complete", 4 to "session_aborted",
    )

    val INTENSITIES = mapOf(0 to "low", 1 to "medium", 2 to "high")

    private val MODES_DEFAULT = listOf(
        "clean", "white_plus", "gum_health", "deep_clean_plus", "tongue_care", "sensitive",
    )

    /** All distinct mode keys any known model can report. */
    val ALL_MODES: Set<String>
        get() = MODES_BY_MODEL.values.flatten().toSet() + MODES_DEFAULT

    /** 0x4080 is a sequential index into the model's own mode list. */
    private val MODES_BY_MODEL = mapOf(
        "HX960X" to listOf("clean", "gum_health", "deep_clean_plus"),
        "HX9120" to listOf("clean", "white_plus", "deep_clean_plus"),
        "HX961X" to listOf("clean", "white_plus", "deep_clean_plus"),
        "HX991X" to listOf("clean", "white_plus", "gum_health", "deep_clean_plus"),
    )

    fun modeForModel(model: String?, value: Int): String? {
        val upper = (model ?: "").uppercase()
        val table = MODES_BY_MODEL.entries.firstOrNull { upper.startsWith(it.key) }?.value
            ?: MODES_DEFAULT
        return table.getOrNull(value)
    }

    fun u16(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    fun u32(b: ByteArray, off: Int): Long =
        (b[off].toLong() and 0xFF) or
            ((b[off + 1].toLong() and 0xFF) shl 8) or
            ((b[off + 2].toLong() and 0xFF) shl 16) or
            ((b[off + 3].toLong() and 0xFF) shl 24)

    fun le16(v: Int): ByteArray = byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte())

    fun le32(v: Long): ByteArray = ByteArray(4) { i -> ((v shr (8 * i)) and 0xFF).toByte() }

    // ------------------------------------------------------------ brush head

    /** Serial of the head's NFC tag as the protocol publishes it (7 bytes, AA:BB:…). */
    fun formatSerial(raw: ByteArray): String =
        raw.joinToString(":") { "%02X".format(java.util.Locale.ROOT, it) }

    /** True when the value names a real head; all zeros is "tag not read". */
    fun isHeadSerial(serial: String?): Boolean =
        !serial.isNullOrEmpty() && serial.any { it != '0' && it != ':' }

    // ------------------------------------------------------------- sensors

    data class PressureFrame(val pressure: Int, val alarm: String?)

    /** Frame type 1 on 0x4130: pressure (int16 LE at 4..6), alarm flag at 6. */
    fun decodePressureFrame(v: ByteArray): PressureFrame? {
        if (v.size < 7 || u16(v, 0) != 1) return null
        val alarm = when (v[6].toInt() and 0xFF) {
            0 -> "ok"; 1 -> "optimal"; 2 -> "too_high"; else -> null
        }
        return PressureFrame(((v[4].toInt() and 0xFF) or ((v[5].toInt() and 0xFF) shl 8)).toShort().toInt(), alarm)
    }

    /** Frame type 2 on 0x4130: temperature in 1/256 °C (uint16 LE at 4..6). */
    fun decodeTemperatureFrame(v: ByteArray): Float? {
        if (v.size < 6 || u16(v, 0) != 2) return null
        return ((v[4].toInt() and 0xFF) or ((v[5].toInt() and 0xFF) shl 8)) / 256f
    }

    data class GyroFrame(
        val ax: Int, val ay: Int, val az: Int,
        val gx: Int, val gy: Int, val gz: Int,
    ) {
        val accelMagnitude: Float
            get() = kotlin.math.sqrt((ax * ax + ay * ay + az * az).toFloat())
    }

    /** Frame type 4 on 0x4130: six int16 LE values (accel xyz, gyro xyz) at 4..16. */
    fun decodeGyroFrame(v: ByteArray): GyroFrame? {
        if (v.size < 16 || u16(v, 0) != 4) return null
        fun s(off: Int): Int = ((v[off].toInt() and 0xFF) or ((v[off + 1].toInt() and 0xFF) shl 8)).toShort().toInt()
        return GyroFrame(s(4), s(6), s(8), s(10), s(12), s(14))
    }

    // ------------------------------------------------------------ sessions

    data class StoredRecord(
        val sessionId: Int,
        val duration: Int,
        val routineLength: Int,
        val mode: String?,
        val modeValue: Int,
        val intensity: String?,
        val timestamp: Long,
    )

    /**
     * Decode the routine record of a stored session, as delivered in a
     * notification (chunked: one leading chunk-number byte).
     */
    fun decodeSessionRecord(record: ByteArray, model: String?): StoredRecord? {
        val base = 1
        if (record.size <= base + 11) return null
        val modeValue = record[base + 10].toInt() and 0xFF
        val routineLength = u16(record, base + 8)
        val duration = u16(record, base + 6)
        if (routineLength <= 0 || routineLength > 3600 || duration > routineLength * 2) return null
        return StoredRecord(
            sessionId = u16(record, base + 4),
            duration = duration,
            routineLength = routineLength,
            mode = modeForModel(model, modeValue),
            modeValue = modeValue,
            intensity = INTENSITIES[record[base + 11].toInt() and 0xFF],
            timestamp = u32(record, base),
        )
    }

    fun announcedLength(header: List<ByteArray>, sessionId: Int): Int? {
        for (raw in header.reversed()) {
            if (raw.size >= 6 && u16(raw, 0) == sessionId) return u32(raw, 2).toInt()
        }
        return null
    }

    /** Seconds of the session brushed too hard, from the pressure summary record (type 5). */
    fun decodePressureSummary(
        piece: ByteArray?,
        header: List<ByteArray>,
        sessionId: Int,
        duration: Int,
    ): Double? {
        if (piece == null || piece.isEmpty() || piece[0].toInt() != 0) return null
        val rec = piece.copyOfRange(1, piece.size)
        if (rec.size < 7) return null
        if (header.isNotEmpty() && announcedLength(header, sessionId) == null) return null
        val high = u16(rec, 1)
        val medium = u16(rec, 3)
        val low = u16(rec, 5)
        val accounted = high + medium + low
        val slack = maxOf(200, (duration * 100 * 0.03).toInt())
        if (kotlin.math.abs(accounted - duration * 100) > slack) return null
        return high / 100.0
    }

    data class StoredHead(val serial: String, val usage: Int, val type: String?)

    /**
     * Decode the brush head record of a stored session (kind 4): chunk byte,
     * head family byte, 7-byte tag id, uint16 usage seconds. Null when the
     * handle read no tag (all zeros).
     */
    fun decodeBrushHeadRecord(piece: ByteArray?): StoredHead? {
        if (piece == null || piece.size < 11 || piece[0].toInt() != 0) return null
        val serialBytes = piece.copyOfRange(2, 9)
        if (serialBytes.all { it.toInt() == 0 }) return null
        return StoredHead(
            serial = formatSerial(serialBytes),
            usage = u16(piece, 9),
            type = BrushHeadType.keyForCode(piece[1].toInt() and 0xFF),
        )
    }
}
