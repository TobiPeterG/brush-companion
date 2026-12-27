package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.BrushHeadType
import io.github.tobipeterg.brushcompanion.data.sessionsLeft
import io.github.tobipeterg.brushcompanion.ui.HomeData
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard

@Composable
internal fun BrushHeadCard(state: BrushState, home: HomeData) {
    // Live value first. Without a connection the last stored head is shown,
    // so the last known wear stays visible on the home screen.
    val liveSerial = state.brushHeadSerial
    val head = home.heads.firstOrNull { it.serial == liveSerial } ?: home.heads.firstOrNull()
    val serial = liveSerial ?: if (state.connected) null else head?.serial
    if (serial == null && home.heads.isEmpty() && liveSerial == null) return
    val wear = (state.brushHeadWear ?: head?.wearPercent)?.coerceIn(0f, 100f)
    val usage = state.brushHeadUsage ?: head?.usageSeconds
    val limit = state.brushHeadLimit ?: head?.limitSeconds
    val typeName = state.brushHeadType ?: head?.type

    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.brushhead_title),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            if (home.heads.size > 1) {
                Text(
                    pluralStringResource(R.plurals.brushhead_history, home.heads.size, home.heads.size),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (serial == null) {
            // Connected, but the handle reports no head: the head was removed.
            Text(
                stringResource(R.string.brushhead_none),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            return@AppCard
        }
        // Data from the stored history instead of a live link: say so, so the
        // numbers are not mistaken for the current state of the handle.
        if (!state.connected) {
            Text(
                stringResource(R.string.stale_from_last_session),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val headType = BrushHeadType.fromKey(typeName)
        if (headType != null) {
            Text(
                brushHeadTypeLabel(headType),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (wear != null) {
            val wearValue = wear.toInt()
            val wearA11y = stringResource(R.string.brushhead_wear_of, wearValue)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { wear / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = wearA11y },
                color = if (wear >= 90f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.brushhead_wear_of, wearValue),
                    fontSize = 12.sp,
                )
                val left = state.brushHeadSessionsLeft
                    ?: sessionsLeft(usage ?: 0, limit ?: BrushHead.DEFAULT_LIMIT_SECONDS)
                Text(
                    pluralStringResource(R.plurals.brushhead_sessions_left, left, left),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (usage != null && limit != null && limit > 0) {
            Text(
                stringResource(R.string.brushhead_usage_seconds, usage, limit),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.brushhead_serial, serial),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (wear != null && wear < 100f) {
            Text(
                stringResource(R.string.brushhead_replaced_hint),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
