package io.github.tobipeterg.brushcompanion.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ui.AppViewModel
import io.github.tobipeterg.brushcompanion.ui.nav.Routes

@Composable
fun SettingsScreen(vm: AppViewModel, nav: NavHostController) {
    val deviceName by vm.deviceName.collectAsStateWithLifecycle()
    val hasHa by vm.hasHa.collectAsStateWithLifecycle()

    SubScreen(title = stringResource(R.string.settings), nav = nav) {
        SettingsEntry(
            title = stringResource(R.string.settings_paired),
            subtitle = deviceName ?: stringResource(R.string.value_unknown),
            onClick = { nav.navigate(Routes.SETTINGS_DEVICE) },
        )
        HorizontalDivider()
        SettingsEntry(
            title = stringResource(R.string.settings_goals),
            subtitle = stringResource(R.string.settings_goals_sub),
            onClick = { nav.navigate(Routes.SETTINGS_GOALS) },
        )
        HorizontalDivider()
        SettingsEntry(
            title = stringResource(R.string.settings_permissions),
            subtitle = stringResource(R.string.settings_permissions_sub),
            onClick = { nav.navigate(Routes.SETTINGS_PERMISSIONS) },
        )
        HorizontalDivider()
        SettingsEntry(
            title = stringResource(R.string.settings_ha),
            subtitle = if (hasHa) stringResource(R.string.settings_ha_connected)
            else stringResource(R.string.settings_ha_not),
            onClick = { nav.navigate(Routes.SETTINGS_HA) },
        )
        HorizontalDivider()
        SettingsEntry(
            title = stringResource(R.string.settings_about),
            subtitle = stringResource(R.string.settings_about_sub),
            onClick = { nav.navigate(Routes.SETTINGS_ABOUT) },
        )
    }
}

@Composable
internal fun SettingsEntry(title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}
