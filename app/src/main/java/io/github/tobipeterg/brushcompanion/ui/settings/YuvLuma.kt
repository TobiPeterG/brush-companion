package io.github.tobipeterg.brushcompanion.ui.settings

import androidx.camera.core.ImageProxy

/**
 * Copies the luminance (Y) plane of a YUV_420_888 CameraX frame into a
 * row-major byte array of size width * height. The Y plane always has a
 * pixel stride of 1 (see android.graphics.ImageFormat.YUV_420_888), so only
 * row padding (rowStride larger than the width) has to be skipped.
 */
internal fun ImageProxy.luminance(): ByteArray {
    val yPlane = planes[0]
    val buffer = yPlane.buffer
    val rowStride = yPlane.rowStride
    val limit = buffer.limit()
    val w = width
    val h = height
    val out = ByteArray(w * h)
    for (row in 0 until h) {
        val offset = row * rowStride
        if (offset >= limit) break
        val count = minOf(w, limit - offset)
        buffer.position(offset)
        buffer.get(out, row * w, count)
    }
    return out
}

/** Decodes a QR code from a CameraX frame; null when no code is visible. */
internal fun ImageProxy.decodeQr(): String? = QrDecoder.decode(luminance(), width, height)
