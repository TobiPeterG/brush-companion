package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.data.Habits
import io.github.tobipeterg.brushcompanion.ui.HomeData

@Composable
internal fun InsightsSection(home: HomeData, state: BrushState) {
    val s = home.stats
    val last = s.last
    val goals = home.goals
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.insights_title))

        val goalReached = s.todaySessions >= goals.dailyBrushGoal
        val remaining = (goals.dailyBrushGoal - s.todaySessions).coerceAtLeast(0)
        InsightCard(
            icon = if (goalReached) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            title = stringResource(R.string.insight_brush_goal_title, goals.dailyBrushGoal),
            body = if (goalReached) stringResource(R.string.insight_brush_goal_done, s.todaySessions)
            else pluralStringResource(
                R.plurals.insight_brush_goal_open, remaining, s.todaySessions, remaining,
            ),
        )

        val twoMin = last != null && last.duration >= goals.minSessionSeconds
        InsightCard(
            icon = if (twoMin) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            title = stringResource(R.string.insight_two_minutes_title),
            body = if (last != null) stringResource(R.string.insight_two_minutes_body, last.duration)
            else stringResource(R.string.insight_brush_twice_body),
        )

        if (last?.pressureSeconds != null && last.pressureSeconds > 0) {
            InsightCard(
                icon = Icons.Filled.Warning,
                title = stringResource(R.string.insight_pressure_title),
                body = stringResource(R.string.insight_pressure_body, last.pressureSeconds.toInt()),
            )
        }

        val flossed = home.todayDone.contains(Habits.FLOSS)
        InsightCard(
            icon = if (flossed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            title = stringResource(R.string.insight_floss_title),
            body = if (flossed) stringResource(R.string.insight_floss_done) else stringResource(R.string.insight_floss_open) +
                " " + stringResource(R.string.insight_floss_body),
        )

        val wear = state.brushHeadWear
        if (wear != null) {
            InsightCard(
                icon = if (wear >= 90f) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                title = stringResource(R.string.insight_head_title),
                body = stringResource(R.string.insight_head_body, wear.toInt()),
            )
        }

        if (s.streak > 1) {
            InsightCard(
                icon = Icons.Filled.CheckCircle,
                title = stringResource(R.string.insight_streak_title),
                body = pluralStringResource(R.plurals.insight_streak_body, s.streak, s.streak),
            )
        }
    }
}
