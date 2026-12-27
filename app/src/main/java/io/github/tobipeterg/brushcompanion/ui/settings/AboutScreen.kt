package io.github.tobipeterg.brushcompanion.ui.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import io.github.tobipeterg.brushcompanion.BuildConfig
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ui.nav.Routes

@Composable
fun AboutScreen(nav: NavHostController) {
    SubScreen(title = stringResource(R.string.settings_about), nav = nav) {
        Text(stringResource(R.string.app_name))
        Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
        Text(stringResource(R.string.about_description))
        if (BuildConfig.DEBUG) {
            SettingsEntry(
                title = stringResource(R.string.debug_title),
                subtitle = stringResource(R.string.debug_sub),
                onClick = { nav.navigate(Routes.SETTINGS_DEBUG) },
            )
        }
    }
}
