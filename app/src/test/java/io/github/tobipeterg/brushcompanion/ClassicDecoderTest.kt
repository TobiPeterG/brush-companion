package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.ble.ClassicDecoder
import io.github.tobipeterg.brushcompanion.data.RoutinePacing
import io.github.tobipeterg.brushcompanion.ble.Gatt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Decoder tests against captures of a real HX999X handle (from the
 * philips_sonicare_ble test fixtures) and synthetic edge cases.
 */
class ClassicDecoderTest {

    private fun hex(s: String): ByteArray =
        s.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    // ------------------------------------------------------- session records

    @Test
    fun sessionRecordDecodesRoutine() {
        // Session 337: 120 s duration, 120 s routine, mode index 2, intensity 2.
        val rec = hex("007d5f07005101780078000002000200")
        val out = ClassicDecoder.decodeSessionRecord(rec, "HX999X")
        assertNotNull(out)
        assertEquals(337, out!!.sessionId)
        assertEquals(120, out.duration)
        assertEquals(120, out.routineLength)
        assertEquals(0, out.modeValue)
        assertEquals("clean", out.mode)
        assertEquals("high", out.intensity)
        assertEquals(0x00075f7dL, out.timestamp)
    }

    @Test
    fun sessionRecordDecodesLowIntensity() {
        val rec = hex("004f6207005201780078000000000001")
        val out = ClassicDecoder.decodeSessionRecord(rec, "HX999X")!!
        assertEquals(338, out.sessionId)
        assertEquals("low", out.intensity)
    }

    @Test
    fun sessionRecordRejectsGarbage() {
        assertNull(ClassicDecoder.decodeSessionRecord(ByteArray(4), "HX999X"))
        // routine length 0
        assertNull(ClassicDecoder.decodeSessionRecord(hex("00000000000000000000000000000000"), "HX999X"))
        // duration larger than twice the routine
        assertNull(ClassicDecoder.decodeSessionRecord(hex("00000000000100e903f4010000000000"), "HX999X"))
    }

    @Test
    fun modeIndexIsModelSpecific() {
        assertEquals("clean", ClassicDecoder.modeForModel("HX991X", 0))
        assertEquals("white_plus", ClassicDecoder.modeForModel("HX991X", 1))
        assertEquals("gum_health", ClassicDecoder.modeForModel("HX991X", 2))
        assertEquals("deep_clean_plus", ClassicDecoder.modeForModel("HX991X", 3))
        assertNull(ClassicDecoder.modeForModel("HX991X", 9))
        // Unknown model falls back to the default table.
        assertEquals("gum_health", ClassicDecoder.modeForModel("HX1234", 2))
    }

    // ---------------------------------------------------- pressure summary

    @Test
    fun pressureSummaryDecodesTooHardSeconds() {
        // Session 337: summary record with 19.7 s of "too hard".
        val header = hex("510109000000210c")
        val rec = hex("0000b107f30d2b19a200")
        val seconds = ClassicDecoder.decodePressureSummary(rec, listOf(header), 337, 120)
        assertEquals(19.69, seconds!!, 0.001)
    }

    @Test
    fun pressureSummaryZeroForGentleSession() {
        val header = hex("500109000000949c")
        val rec = hex("000000000000433e613a")
        assertEquals(0.0, ClassicDecoder.decodePressureSummary(rec, listOf(header), 336, 160)!!, 0.001)
    }

    @Test
    fun pressureSummaryRejectsMismatchedHeaderAndSum() {
        val header = hex("510109000000210c")
        val rec = hex("0000b107f30d2b19a200")
        // Header announces session 336, not 337 -> reject.
        assertNull(ClassicDecoder.decodePressureSummary(rec, listOf(header), 336, 120))
        // Levels do not add up to the duration -> reject.
        assertNull(ClassicDecoder.decodePressureSummary(rec, listOf(header), 337, 200))
    }

    // --------------------------------------------------------- brush head

    @Test
    fun brushHeadRecordDecodesSerialAndUsage() {
        val head = ClassicDecoder.decodeBrushHeadRecord(hex("000141424344454647d204"))!!
        assertEquals("41:42:43:44:45:46:47", head.serial)
        assertEquals(0x04d2, head.usage)
        assertTrue(ClassicDecoder.isHeadSerial(head.serial))
    }

    @Test
    fun brushHeadRecordRejectsZeroSerial() {
        assertNull(ClassicDecoder.decodeBrushHeadRecord(hex("000000000000000000000000")))
        assertFalse(ClassicDecoder.isHeadSerial("00:00:00:00:00:00:00"))
    }

    // ------------------------------------------------------- sensor frames

    @Test
    fun pressureFrameDecodesValueAndAlarm() {
        // type 1, counter 7, pressure 350 (0x015e), alarm state 2 (too high)
        val frame = hex("0100 0700 5e01 02")
        val f = ClassicDecoder.decodePressureFrame(frame)!!
        assertEquals(350, f.pressure)
        assertEquals("too_high", f.alarm)
        assertEquals("ok", ClassicDecoder.decodePressureFrame(hex("01000700000000"))!!.alarm)
        assertEquals("optimal", ClassicDecoder.decodePressureFrame(hex("01000700000001"))!!.alarm)
        assertNull(ClassicDecoder.decodePressureFrame(hex("02000700000000")))
        assertNull(ClassicDecoder.decodePressureFrame(ByteArray(3)))
    }

    @Test
    fun temperatureFrameDecodesFraction() {
        // type 2, counter 1, value 0x2540 = 9536 -> 37.25 °C
        val t = ClassicDecoder.decodeTemperatureFrame(hex("020001004025"))!!
        assertEquals(37.25f, t, 0.01f)
        assertNull(ClassicDecoder.decodeTemperatureFrame(hex("01000100004025")))
    }

    @Test
    fun gyroFrameDecodesSixAxes() {
        val frame = hex("0400 0100 0a00 1400 3200 0100 0200 0300")
        val g = ClassicDecoder.decodeGyroFrame(frame)!!
        assertEquals(10, g.ax)
        assertEquals(20, g.ay)
        assertEquals(50, g.az)
        assertEquals(1, g.gx)
        assertEquals(2, g.gy)
        assertEquals(3, g.gz)
        assertNull(ClassicDecoder.decodeGyroFrame(ByteArray(8)))
    }

    @Test
    fun gyroFrameHandlesNegativeValues() {
        val frame = hex("0400 0100 feff 0000 0000 0000 0000 0000")
        val g = ClassicDecoder.decodeGyroFrame(frame)!!
        assertEquals(-2, g.ax)
    }

    // ----------------------------------------------------------- sectors

    @Test
    fun pacerStepsFollowMode() {
        assertEquals(6, RoutinePacing.pacerSteps("HX991X", "clean", 120))
        assertEquals(8, RoutinePacing.pacerSteps("HX991X", "white_plus", 120))
        assertEquals(10, RoutinePacing.pacerSteps("HX991X", "gum_health", 120))
        // Kids handle: 4 quadrants.
        assertEquals(4, RoutinePacing.pacerSteps("HX6340", "clean", 120))
    }

    @Test
    fun littleEndianWritersMatchTheReaders() {
        assertEquals(0x11223344L, ClassicDecoder.u32(ClassicDecoder.le32(0x11223344L), 0))
        assertEquals(0x1122, ClassicDecoder.u16(ClassicDecoder.le16(0x1122), 0))
        assertEquals(4, ClassicDecoder.le32(1L).size)
        // high bit does not sign-extend
        assertEquals(0xFFFFFFFFL, ClassicDecoder.u32(ClassicDecoder.le32(0xFFFFFFFFL), 0))
    }

    // ---------------------------------------------------------------- GATT

    @Test
    fun gattUuidsFollowTheSharedPrefix() {
        assertEquals(Gatt.u("4010"), Gatt.CHAR_HANDLE_STATE)
        assertEquals("477ea600-a260-11e4-ae37-0002a5d54010", Gatt.CHAR_HANDLE_STATE.toString())
    }
}
