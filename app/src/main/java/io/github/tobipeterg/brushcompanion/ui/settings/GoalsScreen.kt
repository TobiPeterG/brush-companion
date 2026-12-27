package io.github.tobipeterg.brushcompanion.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.data.Habits
import io.github.tobipeterg.brushcompanion.ui.AppViewModel
import io.github.tobipeterg.brushcompanion.ui.home.habitLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalsScreen(vm: AppViewModel, nav: NavHostController) {
    val goals by vm.goalsState.collectAsStateWithLifecycle()

    SubScreen(title = stringResource(R.string.settings_goals), nav = nav) {
        SettingsSection(stringResource(R.string.goals_habits_title)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Habits.all.forEach { id ->
                    HabitToggle(id, habitLabel(id), goals.enabledHabits, vm)
                }
            }
            Text(
                stringResource(R.string.goals_habits_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingsSection(stringResource(R.string.goals_brushing_title)) {
            Text(stringResource(R.string.goals_daily_count))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..4).forEach { n ->
                    FilterChip(
                        selected = goals.dailyBrushGoal == n,
                        onClick = { vm.setDailyBrushGoal(n) },
                        label = { Text(n.toString()) },
                    )
                }
            }
            Text(stringResource(R.string.goals_min_session))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 120, 150, 180).forEach { sec ->
                    FilterChip(
                        selected = goals.minSessionSeconds == sec,
                        onClick = { vm.setMinSessionSeconds(sec) },
                        label = { Text(stringResource(R.string.duration_s, sec)) },
                    )
                }
            }
        }

        SettingsSection(stringResource(R.string.goals_day_title)) {
            Text(stringResource(R.string.goals_day_start))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1, 2, 3, 4, 5, 6).forEach { hour ->
                    FilterChip(
                        selected = goals.dayStartHour == hour,
                        onClick = { vm.setDayStartHour(hour) },
                        label = { Text(stringResource(R.string.goals_day_start_time, hour)) },
                    )
                }
            }
            Text(
                stringResource(R.string.goals_day_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HabitToggle(
    id: String,
    label: String,
    enabled: Set<String>,
    vm: AppViewModel,
) {
    val on = id in enabled
    FilterChip(
        selected = on,
        onClick = { vm.setHabitEnabled(id, !on) },
        label = { Text(label) },
    )
}
