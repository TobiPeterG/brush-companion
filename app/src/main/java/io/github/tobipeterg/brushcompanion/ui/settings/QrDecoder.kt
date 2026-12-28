package io.github.tobipeterg.brushcompanion.ui.settings

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer

/**
 * Pure QR decoding helper, independent of Android: an 8-bit luminance frame
 * in, the decoded text out. Covered by JVM unit tests.
 *
 * No rotation step is needed: the three finder patterns tell ZXing the
 * orientation, so the same code decodes from a portrait or a landscape frame.
 */
object QrDecoder {
    private val HINTS: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
        // Home Assistant renders the pairing QR in the theme's colours, so in
        // dark mode it is light modules on a dark background. ZXing only
        // reads such an inverted code when told to try the inverted image.
        DecodeHintType.ALSO_INVERTED to true,
    )

    /** Decodes a QR code from a luminance frame, or returns null when none is visible. */
    fun decode(luma: ByteArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || luma.size < width * height) return null
        val source = PlanarYUVLuminanceSource(luma, width, height, 0, 0, width, height, false)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        // A fresh reader per frame: MultiFormatReader keeps per-decode state.
        val reader = MultiFormatReader().apply { setHints(HINTS) }
        return try {
            reader.decodeWithState(bitmap).text
        } catch (e: ReaderException) {
            null
        } finally {
            reader.reset()
        }
    }
}
