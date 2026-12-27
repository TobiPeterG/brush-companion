package io.github.tobipeterg.brushcompanion.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ui.AppViewModel

@Composable
fun PairedDeviceScreen(vm: AppViewModel, nav: NavHostController) {
    val deviceName by vm.deviceName.collectAsStateWithLifecycle()
    val state by vm.brushState.collectAsStateWithLifecycle()

    SubScreen(title = stringResource(R.string.settings_paired), nav = nav) {
        Text(deviceName ?: stringResource(R.string.value_unknown), fontSize = 18.sp)
        if (state.connected) {
            Text(
                stringResource(R.string.status_connected) + (state.model?.let { " · $it" } ?: ""),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            vm.unpair()
            nav.popBackStack()
        }) { Text(stringResource(R.string.settings_unpair)) }
    }
}
