package io.github.tobipeterg.brushcompanion

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import io.github.tobipeterg.brushcompanion.ui.settings.QrDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrDecoderTest {

    private val link = "brush-companion://pair?v=1&url=https%3A%2F%2Fha.example.org" +
        "&name=Tobias%27%20Sonicare&token=abcDEF123_-xyz"

    private class Frame(val luma: ByteArray, val width: Int, val height: Int)

    /** Renders [text] as a QR code and returns it as a luminance frame on a quiet white border. */
    private fun qrFrame(
        text: String,
        size: Int = 480,
        quiet: Int = 40,
        inverted: Boolean = false,
    ): Frame {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val w = size + 2 * quiet
        val h = size + 2 * quiet
        val background = if (inverted) 0x00.toByte() else 0xFF.toByte()
        val foreground = if (inverted) 0xFF.toByte() else 0x00.toByte()
        val luma = ByteArray(w * h) { background }
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (matrix.get(x, y)) luma[(y + quiet) * w + (x + quiet)] = foreground
            }
        }
        return Frame(luma, w, h)
    }

    /** Rotates a luminance frame clockwise by 90/180/270 degrees. */
    private fun rotate(frame: Frame, degrees: Int): Frame {
        val w = frame.width
        val h = frame.height
        val out = ByteArray(w * h)
        when (degrees) {
            90 -> for (y in 0 until h) for (x in 0 until w) out[x * h + (h - 1 - y)] = frame.luma[y * w + x]
            180 -> for (y in 0 until h) for (x in 0 until w) out[(h - 1 - y) * w + (w - 1 - x)] = frame.luma[y * w + x]
            270 -> for (y in 0 until h) for (x in 0 until w) out[(w - 1 - x) * h + y] = frame.luma[y * w + x]
        }
        return if (degrees == 0 || degrees == 180) Frame(out, w, h) else Frame(out, h, w)
    }

    @Test
    fun decodesAPairingLink() {
        val frame = qrFrame(link)
        assertEquals(link, QrDecoder.decode(frame.luma, frame.width, frame.height))
    }

    @Test
    fun decodesWithoutAnyRotationStep() {
        // The camera frame arrives in sensor orientation; ZXing finds the code
        // from the finder patterns, so a rotated frame needs no pixel rotation.
        val plain = qrFrame(link)
        for (degrees in listOf(90, 180, 270)) {
            val rotated = rotate(plain, degrees)
            assertEquals(
                "rotation $degrees",
                link,
                QrDecoder.decode(rotated.luma, rotated.width, rotated.height),
            )
        }
    }

    @Test
    fun decodesAnInvertedCode() {
        // Home Assistant draws the pairing QR in the theme colours: in dark
        // mode that is light modules on a dark background. ZXing only reads
        // those when ALSO_INVERTED is set.
        val frame = qrFrame(link, inverted = true)
        assertEquals(link, QrDecoder.decode(frame.luma, frame.width, frame.height))
    }

    @Test
    fun returnsNullWhenThereIsNoCode() {
        val blank = ByteArray(100 * 100) { 0xFF.toByte() }
        assertNull(QrDecoder.decode(blank, 100, 100))
    }

    @Test
    fun rejectsInconsistentFrames() {
        assertNull(QrDecoder.decode(ByteArray(10), 10, 10))
        assertNull(QrDecoder.decode(ByteArray(0), 0, 0))
    }
}
