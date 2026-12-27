package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.data.Tip
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard
import io.github.tobipeterg.brushcompanion.ui.widgets.SourceLink

@Composable
internal fun TipOfDayCard(tip: Tip, onLearnMore: () -> Unit) {
    AppCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
        Text(
            stringResource(R.string.tips_of_the_day),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Text(
            stringResource(tip.title),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(top = 2.dp),
        )
        Text(
            stringResource(tip.body),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(top = 2.dp),
        )
        SourceLink(tip.sourceUrl, tip.sourceHost, Modifier.padding(top = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onLearnMore) {
                Text(stringResource(R.string.tips_learn_more))
            }
        }
    }
}
