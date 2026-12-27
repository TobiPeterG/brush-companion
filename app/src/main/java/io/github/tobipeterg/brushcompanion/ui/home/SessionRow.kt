package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.data.Session
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * One session card. [onIgnore] marks a session as excluded from statistics,
 * [onRestore] brings an ignored session back into the statistics. Ignored
 * sessions are drawn dimmed and show the restore button instead of the bin.
 */
@Composable
internal fun SessionRow(
    session: Session,
    onIgnore: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
) {
    var confirm by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(zone)
    val time = formatter.format(Instant.ofEpochMilli(session.startedAt))
    val contentAlpha = if (session.ignored) 0.4f else 1f

    Card(shape = RoundedCornerShape(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).alpha(contentAlpha)) {
                Text(time, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                val modeName = modeLabel(session.mode) ?: stringResource(R.string.value_unknown)
                val suffix = if (session.ignored) "  ·  " + stringResource(R.string.session_ignored) else ""
                Text(
                    durationText(session.duration) + "  ·  " + modeName + suffix,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (session.source == "ha") {
                // Plain label, not a chip: there is no click action behind it.
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.alpha(contentAlpha),
                ) {
                    Text(
                        stringResource(R.string.source_ha),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            if (onIgnore != null && !session.ignored) {
                IconButton(
                    onClick = { confirm = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.session_ignore),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (onRestore != null && session.ignored) {
                IconButton(
                    onClick = { confirmRestore = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.session_restore),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text(stringResource(R.string.session_restore_title)) },
            text = { Text(stringResource(R.string.session_restore_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = false
                    onRestore?.invoke()
                }) { Text(stringResource(R.string.session_restore_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) { Text(stringResource(R.string.session_ignore_cancel)) }
            },
        )
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.session_ignore_title)) },
            text = { Text(stringResource(R.string.session_ignore_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onIgnore?.invoke()
                }) { Text(stringResource(R.string.session_ignore_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.session_ignore_cancel)) }
            },
        )
    }
}
