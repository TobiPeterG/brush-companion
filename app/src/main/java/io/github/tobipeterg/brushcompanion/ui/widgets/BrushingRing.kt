package io.github.tobipeterg.brushcompanion.ui.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Circular brushing progress with one segment per pacer step (the buzz
 * that tells you to move on). Segments fill one after another.
 */
@Composable
fun BrushingRing(
    elapsedSeconds: Int,
    routineLength: Int,
    steps: Int,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val fraction = if (routineLength > 0) (elapsedSeconds.toFloat() / routineLength).coerceIn(0f, 1f) else 0f
    val remaining = (routineLength - elapsedSeconds).coerceAtLeast(0)

    Box(modifier = modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(220.dp)) {
            val stroke = 22.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            val gapDeg = if (steps > 1) 4f else 0f

            // track segments
            val segSweep = (360f / steps)
            for (i in 0 until steps) {
                drawArc(
                    color = track,
                    startAngle = -90f + i * segSweep + gapDeg / 2,
                    sweepAngle = segSweep - gapDeg,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt),
                )
            }
            // filled part: draw each segment partially, in order
            val filledSegments = fraction * steps
            for (i in 0 until steps) {
                val local = (filledSegments - i).coerceIn(0f, 1f)
                if (local <= 0f) break
                drawArc(
                    color = primary,
                    startAngle = -90f + i * segSweep + gapDeg / 2,
                    sweepAngle = (segSweep - gapDeg) * local,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val mins = remaining / 60
            val secs = remaining % 60
            Text(
                text = if (remaining >= 60) String.format(java.util.Locale.ROOT, "%d:%02d", mins, secs) else remaining.toString(),
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = buildString {
                    append("${elapsedSeconds}s / ${routineLength}s")
                },
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
