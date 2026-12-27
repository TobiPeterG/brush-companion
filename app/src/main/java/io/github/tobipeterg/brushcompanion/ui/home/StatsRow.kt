package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ui.HomeData

@Composable
internal fun StatsRow(home: HomeData) {
    val s = home.stats
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatCard(
            title = stringResource(R.string.today),
            value = stringResource(R.string.sessions_count, s.todaySessions),
            sub = durationText(s.todaySeconds),
            modifier = Modifier.weight(1f),
        )
        StatCard(
            title = pluralStringResource(R.plurals.streak_days, s.streak, s.streak),
            value = pluralStringResource(R.plurals.sessions_last7, s.last7Sessions, s.last7Sessions),
            sub = durationText(s.avgDuration7),
            modifier = Modifier.weight(1f),
        )
        StatCard(
            title = stringResource(R.string.total_sessions),
            value = stringResource(R.string.sessions_count, s.totalSessions),
            sub = durationText(s.totalSeconds),
            modifier = Modifier.weight(1f),
        )
    }
}
