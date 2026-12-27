package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ble.BleLog
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard

@Composable
internal fun RawLogCard() {
    val entries by BleLog.entries.collectAsStateWithLifecycle()
    if (entries.isEmpty()) return
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.rawlog_title),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { BleLog.clear() }) {
                Text(stringResource(R.string.rawlog_clear), fontSize = 12.sp)
            }
        }
        Text(
            stringResource(R.string.rawlog_hint),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        entries.sortedBy { it.name }.forEach { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                Text(
                    stringResource(R.string.rawlog_entry, e.name, e.short, e.count),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    e.hex,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1.4f),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
