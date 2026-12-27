package io.github.tobipeterg.brushcompanion.ui.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.tobipeterg.brushcompanion.R

/**
 * Small "Source: <host>" link under a tip. Opens the source page in the browser.
 */
@Composable
fun SourceLink(url: String, host: String, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.padding(top = 6.dp)) {
        Text(
            text = stringResource(R.string.tip_source_link, host),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.clickable { uriHandler.openUri(url) },
        )
    }
}
