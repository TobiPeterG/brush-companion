package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.data.SessionWeek
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Week switcher above the home screen's session list: "‹ 28.12.2026 – 03.01.2027 ›".
 * The arrows only move one week at a time; [SessionWeek.hasNewer] and
 * [SessionWeek.hasOlder] disable them at the ends of the available history.
 */
@Composable
internal fun SessionWeekNav(
    week: SessionWeek,
    onNewer: () -> Unit,
    onOlder: () -> Unit,
) {
    val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onOlder, enabled = week.hasOlder) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.week_older),
            )
        }
        Text(
            stringResource(
                R.string.week_range,
                week.start.format(dateFormat),
                week.end.format(dateFormat),
            ),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        IconButton(onClick = onNewer, enabled = week.hasNewer) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.week_newer),
            )
        }
    }
}
