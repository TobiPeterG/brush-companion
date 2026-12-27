package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ui.HomeData
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard
import java.time.format.TextStyle
import java.util.Locale

/** Line height of the small chart labels; also reserved per column above. */
private val LabelLineHeight = 12.sp

@Composable
internal fun Last7Chart(home: HomeData) {
    val days = home.stats.last7
    val maxSessions = days.maxOfOrNull { it.sessions }?.coerceAtLeast(1) ?: 1
    AppCard(contentPadding = 16.dp) {
        Text(
            stringResource(R.string.last7),
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
        Text(
            stringResource(R.string.last7_total, durationText(home.stats.last7Seconds)),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        // Row height follows the label line height (12 sp), so a larger system
        // font scale grows the chart instead of squeezing the weekday label
        // out of the fixed row.
        val labelDp = with(LocalDensity.current) { LabelLineHeight.toDp() }
        Row(
            modifier = Modifier.fillMaxWidth().height((54f + 2 * labelDp.value).dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            days.forEach { day ->
                val fraction = day.sessions.toFloat() / maxSessions
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (day.sessions > 0) {
                        // Explicit line height: the Material default of the
                        // inherited bodyLarge style is 24 sp, which made a
                        // column taller than the fixed 80 dp row and pushed
                        // the weekday label out of sight.
                        Text(day.sessions.toString(), fontSize = 10.sp, lineHeight = LabelLineHeight)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((4 + 50 * fraction).dp)
                            .padding(horizontal = 6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (day.sessions > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxSize(),
                        ) {}
                    }
                    Text(
                        day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        fontSize = 10.sp,
                        lineHeight = LabelLineHeight,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
