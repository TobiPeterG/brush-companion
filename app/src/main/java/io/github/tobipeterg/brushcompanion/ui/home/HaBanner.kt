package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard

@Composable
internal fun HaBanner(onConnect: () -> Unit, onIgnore: () -> Unit) {
    AppCard(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentPadding = 16.dp,
    ) {
        Text(
            stringResource(R.string.ha_banner_title),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        Text(
            stringResource(R.string.ha_banner_sub),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onConnect) { Text(stringResource(R.string.ha_connect)) }
            OutlinedButton(onClick = onIgnore) { Text(stringResource(R.string.ha_ignore)) }
        }
    }
}
