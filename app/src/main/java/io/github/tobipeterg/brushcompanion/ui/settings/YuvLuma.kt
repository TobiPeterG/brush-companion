package io.github.tobipeterg.brushcompanion.ui.settings

import androidx.camera.core.ImageProxy

/**
 * Copies the luminance (Y) plane of a YUV_420_888 CameraX frame into a
 * row-major byte array of size width * height. Row padding (rowStride larger
 * than the width) is dropped.
 */
internal fun ImageProxy.luminance(): ByteArray {
    val yPlane = planes[0]
    val buffer = yPlane.buffer
    val rowStride = yPlane.rowStride
    val pixelStride = yPlane.pixelStride
    val w = width
    val h = height
    val out = ByteArray(w * h)
    val limit = buffer.limit()
    if (pixelStride == 1) {
        for (row in 0 until h) {
            val offset = row * rowStride
            if (offset >= limit) break
            val count = minOf(w, limit - offset)
            buffer.position(offset)
            buffer.get(out, row * w, count)
        }
    } else {
        for (row in 0 until h) {
            val base = row * rowStride
            for (col in 0 until w) {
                val index = base + col * pixelStride
                if (index >= limit) break
                out[row * w + col] = buffer.get(index)
            }
        }
    }
    return out
}

/** Decodes a QR code from a CameraX frame, honouring its reported rotation. */
internal fun ImageProxy.decodeQr(): String? {
    val luma = luminance()
    val frame = QrDecoder.rotate(luma, width, height, imageInfo.rotationDegrees)
    return QrDecoder.decode(frame.luma, frame.width, frame.height)
}
