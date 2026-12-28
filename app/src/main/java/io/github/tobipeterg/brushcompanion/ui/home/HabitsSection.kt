package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.data.Habits
import io.github.tobipeterg.brushcompanion.ui.HomeData

@Composable
internal fun HabitsSection(home: HomeData, onToggle: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.habits_title))
        if (home.goals.enabledHabits.isEmpty()) return@Column
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Habits.all.filter { it in home.goals.enabledHabits }.forEach { id ->
                HabitChip(
                    id,
                    label = habitLabel(id),
                    selected = home.todayDone.contains(id),
                    onToggle = onToggle,
                )
            }
        }
        Text(
            stringResource(R.string.habits_hint),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
