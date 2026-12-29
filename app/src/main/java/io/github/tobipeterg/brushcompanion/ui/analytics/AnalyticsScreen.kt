package io.github.tobipeterg.brushcompanion.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.data.Analytics
import io.github.tobipeterg.brushcompanion.ui.AppViewModel
import io.github.tobipeterg.brushcompanion.ui.home.SessionRow
import io.github.tobipeterg.brushcompanion.ui.home.SessionWeekNav
import io.github.tobipeterg.brushcompanion.ui.home.intensityLabel
import io.github.tobipeterg.brushcompanion.ui.home.modeLabel
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard
import io.github.tobipeterg.brushcompanion.ui.home.durationText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.IsoFields
import java.util.Locale

private val PERIODS = listOf(7, 30, 90, 365)

@Composable
fun AnalyticsScreen(vm: AppViewModel) {
    val analytics by vm.analytics.collectAsStateWithLifecycle()
    val period by vm.analyticsPeriod.collectAsStateWithLifecycle()
    val week by vm.weekView.collectAsStateWithLifecycle()

    // Start at the current week every time the tab is opened again.
    DisposableEffect(Unit) { onDispose { vm.resetWeek() } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.tab_analytics), style = MaterialTheme.typography.headlineSmall)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PERIODS.forEach { days ->
                    val label = when (days) {
                        365 -> stringResource(R.string.period_year)
                        else -> pluralStringResource(R.plurals.period_days, days, days)
                    }
                    FilterChip(
                        selected = period == days,
                        onClick = { vm.setAnalyticsDays(days) },
                        label = { Text(label) },
                    )
                }
            }
        }

        item { SummaryCard(analytics) }
        item { DailyChart(analytics) }
        item { WeekdayChart(analytics) }
        item { ModeCard(analytics) }
        item { PressureCard(analytics) }

        item {
            Text(stringResource(R.string.analytics_recent), style = MaterialTheme.typography.titleMedium)
        }
        item {
            SessionWeekNav(
                week = week,
                onNewer = { vm.showNewerWeek() },
                onOlder = { vm.showOlderWeek() },
            )
        }
        if (week.sessions.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.no_sessions_in_week),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                )
            }
        } else {
            items(week.sessions, key = { it.key }) { session ->
                SessionRow(
                    session,
                    onIgnore = { vm.ignoreSession(session.key) },
                    onRestore = { vm.restoreSession(session.key) },
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(a: Analytics) {
    AppCard(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.analytics_summary), style = MaterialTheme.typography.titleSmall)
            StatRow(stringResource(R.string.analytics_sessions), a.sessions.toString())
            StatRow(stringResource(R.string.analytics_total_time), durationText(a.totalSeconds))
            StatRow(stringResource(R.string.analytics_avg_duration), durationText(a.avgDuration))
            StatRow(
                stringResource(R.string.analytics_per_day),
                stringResource(R.string.analytics_per_day_value, a.avgSessionsPerDay),
            )
            StatRow(stringResource(R.string.analytics_days_with), "${a.daysWithBrushing} / ${a.observedDays}")
            StatRow(stringResource(R.string.analytics_streak_current), a.currentStreak.toString())
            StatRow(stringResource(R.string.analytics_streak_max), a.maxStreak.toString())
            if (a.sessions > 0) {
                StatRow(stringResource(R.string.analytics_longest), durationText(a.longestSession))
                StatRow(stringResource(R.string.analytics_shortest), durationText(a.shortestSession))
            }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp)
    }
}

/** One labelled bar of [BarChart]: full height fraction, colour, value label and caption. */
private data class Bar(
    val fraction: Float,
    val highlighted: Boolean,
    val caption: String? = null,
    val value: String? = null,
)

/** Line height of the small chart labels; also reserved per bar in [BarChart]. */
private val ChartLabelLineHeight = 12.sp

/**
 * Shared vertical bar chart used by the daily and weekday cards. [heightDp]
 * is the maximum bar height; every bar gets at least a 4 dp stub so empty
 * days are still visible. The row reserves exactly the bar height plus the
 * space for the optional value label and the caption, so the labels cannot
 * be squeezed out of the fixed height (as happened with the inherited
 * 24 sp line height of bodyLarge).
 */
@Composable
private fun BarChart(bars: List<Bar>, heightDp: Float, spacingDp: Int, barColor: Color, dimColor: Color) {
    val labelHeightDp = with(LocalDensity.current) { ChartLabelLineHeight.toDp() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .height((heightDp + 4f + 2 * labelHeightDp.value).dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(spacingDp.dp),
    ) {
        bars.forEach { bar ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                if (bar.value != null) {
                    Text(
                        bar.value,
                        fontSize = 10.sp,
                        lineHeight = ChartLabelLineHeight,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((4 + heightDp * bar.fraction.coerceIn(0f, 1f)).dp)
                        .padding(horizontal = 1.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(2.dp),
                        color = if (bar.highlighted) barColor else dimColor,
                        modifier = Modifier.fillMaxSize(),
                    ) {}
                }
                if (bar.caption != null) {
                    Text(
                        bar.caption,
                        fontSize = 10.sp,
                        lineHeight = ChartLabelLineHeight,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Formats an average like 1.0 as "1" and 1.45 as "1.45" (at most two decimals). */
private fun formatAverage(value: Float, locale: Locale): String {
    val text = String.format(locale, "%.2f", value)
    return text.trimEnd('0').trimEnd('.', ',')
}

/** Key that identifies one ISO calendar week (week-based year + week number). */
private fun weekKey(date: LocalDate): Int =
    date.get(IsoFields.WEEK_BASED_YEAR) * 100 + date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)

/** Bar chart: sessions per day (short periods) or per calendar week. */
@Composable
private fun DailyChart(a: Analytics) {
    if (a.days.isEmpty()) return
    // Short periods show one bar per day, longer ones one bar per calendar
    // week (ISO). The title says which, so the two views are not confused.
    val short = a.days.size <= 31
    AppCard {
        Text(
            stringResource(if (short) R.string.analytics_daily_title else R.string.analytics_weekly_title),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            stringResource(R.string.analytics_completed_note),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val buckets: List<Pair<String?, Int>> = if (short) {
            a.days.map { d -> d.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()) to d.sessions }
        } else {
            // Group by ISO week so every bar is one real calendar week (the
            // window's first/last week may be partial). 13 weeks still have
            // room for a week number and a value, 52 weeks have not.
            a.days
                .groupBy { weekKey(it.date) }
                .entries
                .sortedBy { it.key }
                .map { (_, days) ->
                    val label = if (days.size > 0 && a.days.size <= 95) {
                        days.first().date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR).toString()
                    } else null
                    label to days.sumOf { it.sessions }
                }
        }
        val max = buckets.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
        val bars = buckets.map { (caption, count) ->
            Bar(
                fraction = count.toFloat() / max,
                // Any day/week with sessions is drawn in the accent colour,
                // long periods included. Marking only the short period as
                // "highlighted" left the 90/365-day chart with dim bars in
                // surfaceVariant, which is all but identical to the card
                // background in the dynamic colour scheme -> empty chart.
                highlighted = count > 0,
                caption = caption,
                // 13 weekly bars still have room for a number above; 52 do not.
                value = if (short || buckets.size <= 14) count.toString() else null,
            )
        }
        BarChart(
            bars = bars,
            heightDp = 70f,
            spacingDp = 1,
            barColor = MaterialTheme.colorScheme.primary,
            dimColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
        )
    }
}

/** Sessions per weekday, averaged over the number of that weekday in the period. */
@Composable
private fun WeekdayChart(a: Analytics) {
    if (a.avgSessionsPerWeekday.all { it == 0f }) return
    val max = a.avgSessionsPerWeekday.maxOrNull()?.coerceAtLeast(0.01f) ?: 1f
    AppCard {
        Text(stringResource(R.string.analytics_weekday_title), style = MaterialTheme.typography.titleSmall)
        // Say what the average is divided by: the observed days, not the
        // whole selected period (the app cannot have data before it existed).
        Text(
            pluralStringResource(R.plurals.analytics_weekday_basis, a.observedDays, a.observedDays),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val locale = Locale.getDefault()
        val bars = a.avgSessionsPerWeekday.mapIndexed { i, avg ->
            Bar(
                fraction = avg / max,
                highlighted = avg > 0f,
                caption = DayOfWeek.entries[i].getDisplayName(TextStyle.NARROW, locale),
                value = formatAverage(avg, locale),
            )
        }
        BarChart(
            bars = bars,
            heightDp = 55f,
            spacingDp = 6,
            barColor = MaterialTheme.colorScheme.tertiary,
            dimColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
        )
    }
}

@Composable
private fun ModeCard(a: Analytics) {
    if (a.modeCounts.isEmpty() && a.intensityCounts.isEmpty()) return
    AppCard(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.analytics_modes_title), style = MaterialTheme.typography.titleSmall)
        a.modeCounts.forEach { (mode, count) ->
            StatRow(label = modeLabel(mode) ?: mode, value = "$count")
        }
        if (a.intensityCounts.isNotEmpty()) {
            Text(
                stringResource(R.string.intensity_label),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            a.intensityCounts.forEach { (level, count) -> StatRow(intensityLabel(level) ?: level, "$count") }
        }
    }
}

@Composable
private fun PressureCard(a: Analytics) {
    if (a.pressureSessions == 0) return
    AppCard(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.analytics_pressure_title), style = MaterialTheme.typography.titleSmall)
        StatRow(stringResource(R.string.analytics_pressure_sessions), "${a.tooHardSessions} / ${a.pressureSessions}")
        StatRow(stringResource(R.string.analytics_pressure_time), durationText(a.tooHardSeconds))
    }
}
