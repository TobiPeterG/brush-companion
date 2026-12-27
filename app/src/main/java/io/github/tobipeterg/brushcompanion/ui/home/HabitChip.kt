package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun HabitChip(id: String, label: String, selected: Boolean, onToggle: (String) -> Unit) {
    FilterChip(
        selected = selected,
        onClick = { onToggle(id) },
        label = { Text(label, fontSize = 12.sp) },
        leadingIcon = if (selected) {
            { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
        } else null,
    )
}
