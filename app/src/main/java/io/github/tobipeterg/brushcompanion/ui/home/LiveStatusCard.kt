package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.data.RoutinePacing
import io.github.tobipeterg.brushcompanion.ui.widgets.BrushingRing

@Composable
internal fun LiveStatusCard(state: BrushState) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val connectionText = when {
                state.connected -> stringResource(R.string.status_connected)
                state.connecting -> stringResource(R.string.status_connecting)
                else -> stringResource(R.string.status_disconnected)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    connectionText,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val handleText = handleStateLabel(state)
            Text(
                handleText,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp),
            )

            if (state.isBrushing) {
                val elapsed = state.brushingTime ?: 0
                val routine = state.routineLength ?: 120
                val steps = RoutinePacing.pacerSteps(state.model, state.mode, routine)
                Spacer(Modifier.height(8.dp))
                val ringDescription = stringResource(
                    R.string.brushing_progress_a11y,
                    progressPercent(elapsed, routine),
                )
                BrushingRing(
                    elapsedSeconds = elapsed,
                    routineLength = routine,
                    steps = steps,
                    modifier = Modifier.semantics { contentDescription = ringDescription },
                )
                Text(
                    stringResource(R.string.brushing_progress_value, progressPercent(elapsed, routine)),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                InfoChip(stringResource(R.string.mode_label), modeLabel(state.mode))
                InfoChip(stringResource(R.string.intensity_label), intensityLabel(state.intensity))
                val battery = state.battery
                if (battery != null) {
                    InfoChip(stringResource(R.string.battery), stringResource(R.string.battery_percent, battery))
                }
            }
        }
    }
}

private fun progressPercent(elapsed: Int, routine: Int): Int =
    if (routine > 0) (elapsed * 100 / routine).coerceIn(0, 100) else 0
