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

    /** Renders [text] as a QR code and returns it as a luminance frame on a quiet white border. */
    private fun qrFrame(text: String, size: Int = 480, quiet: Int = 40): QrDecoder.Frame {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val w = size + 2 * quiet
        val h = size + 2 * quiet
        val luma = ByteArray(w * h) { 0xFF.toByte() }
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (matrix.get(x, y)) luma[(y + quiet) * w + (x + quiet)] = 0
            }
        }
        return QrDecoder.Frame(luma, w, h)
    }

    @Test
    fun decodesAPairingLink() {
        val frame = qrFrame(link)
        assertEquals(link, QrDecoder.decode(frame.luma, frame.width, frame.height))
    }

    @Test
    fun decodesAfterRotation() {
        val plain = qrFrame(link)
        for (degrees in listOf(90, 180, 270)) {
            val rotated = QrDecoder.rotate(plain.luma, plain.width, plain.height, degrees)
            assertEquals("rotation $degrees", link, QrDecoder.decode(rotated.luma, rotated.width, rotated.height))
        }
    }

    @Test
    fun rotationIsReversible() {
        val w = 5
        val h = 3
        val original = ByteArray(w * h) { it.toByte() }
        val r90 = QrDecoder.rotate(original, w, h, 90)
        assertEquals(h, r90.width)
        assertEquals(w, r90.height)
        val back = QrDecoder.rotate(r90.luma, r90.width, r90.height, 270)
        assertEquals(original.toList(), back.luma.toList())

        val r180 = QrDecoder.rotate(original, w, h, 180)
        assertEquals(original.toList(), QrDecoder.rotate(r180.luma, w, h, 180).luma.toList())
    }

    @Test
    fun returnsNullWhenThereIsNoCode() {
        val blank = QrDecoder.Frame(ByteArray(100 * 100) { 0xFF.toByte() }, 100, 100)
        assertNull(QrDecoder.decode(blank.luma, blank.width, blank.height))
    }

    @Test
    fun rejectsInconsistentFrames() {
        assertNull(QrDecoder.decode(ByteArray(10), 10, 10))
        assertNull(QrDecoder.decode(ByteArray(0), 0, 0))
    }
}
