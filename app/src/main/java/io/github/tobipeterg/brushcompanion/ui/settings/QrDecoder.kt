package io.github.tobipeterg.brushcompanion.ui.settings

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer

/**
 * Pure QR decoding helpers, independent of Android: an 8-bit luminance frame
 * in, the decoded text out. Covered by JVM unit tests.
 */
object QrDecoder {
    private val HINTS: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )

    /** One luminance frame: row-major, [width] * [height] bytes. */
    class Frame(val luma: ByteArray, val width: Int, val height: Int)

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

    /**
     * Rotates a luminance frame clockwise by [degrees] (a multiple of 90, as
     * CameraX reports in ImageInfo.rotationDegrees). Other values leave the
     * frame unchanged.
     */
    fun rotate(luma: ByteArray, width: Int, height: Int, degrees: Int): Frame {
        val normalized = ((degrees % 360) + 360) % 360
        if (normalized == 0 || width <= 0 || height <= 0) return Frame(luma, width, height)
        val out = ByteArray(width * height)
        return when (normalized) {
            90 -> {
                // New size: height x width.
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        out[x * height + (height - 1 - y)] = luma[y * width + x]
                    }
                }
                Frame(out, height, width)
            }
            180 -> {
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        out[(height - 1 - y) * width + (width - 1 - x)] = luma[y * width + x]
                    }
                }
                Frame(out, width, height)
            }
            270 -> {
                // New size: height x width.
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        out[(width - 1 - x) * height + y] = luma[y * width + x]
                    }
                }
                Frame(out, height, width)
            }
            else -> Frame(luma, width, height)
        }
    }
}
