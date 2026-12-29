package io.github.tobipeterg.brushcompanion.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ha.PairLink
import io.github.tobipeterg.brushcompanion.ui.AppViewModel
import io.github.tobipeterg.brushcompanion.ui.FailureReason
import io.github.tobipeterg.brushcompanion.ui.LoadState

@Composable
fun HaSettingsScreen(vm: AppViewModel, nav: NavHostController) {
    val hasHa by vm.hasHa.collectAsStateWithLifecycle()
    val state by vm.haState.collectAsStateWithLifecycle()

    var url by remember { mutableStateOf(vm.haUrl ?: "") }
    var token by remember { mutableStateOf(vm.haToken ?: "") }
    var tokenVisible by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        if (state is LoadState.Done) {
            // Re-read the stored values after a successful save.
            url = vm.haUrl ?: url
            token = vm.haToken ?: token
        }
    }

    // Prefill the fields from a pairing link (deep link or QR scan) so a
    // failed connection can be retried or checked by hand.
    val link by vm.pairLink.collectAsStateWithLifecycle()
    LaunchedEffect(link) {
        link?.let {
            url = it.url
            token = it.token
        }
    }

    val busy = state is LoadState.Loading

    SubScreen(title = stringResource(R.string.settings_ha), nav = nav) {
        if (!hasHa) {
            Text(stringResource(R.string.ha_setup_intro), fontSize = 14.sp)
            Text(
                stringResource(R.string.ha_setup_instructions),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(stringResource(R.string.settings_ha_connected), fontSize = 14.sp)
        }

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text(stringResource(R.string.ha_url)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text(stringResource(R.string.ha_token)) },
            singleLine = true,
            // Masked by default: the field holds the stored secret. The
            // toggle lets the user check what was pasted.
            visualTransformation = if (tokenVisible) VisualTransformation.None
            else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { tokenVisible = !tokenVisible }) {
                    Text(
                        stringResource(
                            if (tokenVisible) R.string.ha_token_hide else R.string.ha_token_show,
                        ),
                        fontSize = 12.sp,
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        var scanning by remember { mutableStateOf(false) }
        if (scanning) {
            QrScannerDialog(
                onResult = { text ->
                    scanning = false
                    val link = PairLink.parse(text)
                    if (link != null) {
                        scanError = false
                        url = link.url
                        token = link.token
                        vm.saveHa(link.url, link.token)
                    } else {
                        scanError = true
                    }
                },
                onDismiss = { scanning = false },
            )
        }
        if (scanError) {
            Text(
                stringResource(R.string.qr_not_a_pair_link),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !busy && url.isNotBlank() && token.isNotBlank(),
                onClick = { vm.saveHa(url.trim(), token.trim()) },
            ) { Text(stringResource(R.string.ha_save)) }
            OutlinedButton(enabled = !busy, onClick = { scanning = true }) {
                Text(stringResource(R.string.ha_scan_qr))
            }
        }

        if (hasHa) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = { vm.syncNow() }) {
                    Text(stringResource(R.string.ha_sync_now))
                }
                OutlinedButton(enabled = !busy, onClick = { vm.testHaConnection() }) {
                    Text(stringResource(R.string.ha_test))
                }
            }
        }

        when (val s = state) {
            is LoadState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.loading), fontSize = 12.sp)
            }
            is LoadState.Checked -> Text(
                checkedText(s),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            is LoadState.Synced -> Text(
                syncText(s),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            is LoadState.Failed -> Text(
                failureText(s),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error,
            )
            LoadState.Idle -> {}
        }

        if (hasHa) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(enabled = !busy, onClick = { vm.clearHa() }) {
                Text(stringResource(R.string.ha_disconnect))
            }
        }
    }
}

@Composable
private fun checkedText(s: LoadState.Checked): String =
    if (s.name.isNullOrBlank()) stringResource(R.string.ha_state_checked)
    else stringResource(R.string.ha_state_checked_with, s.name)

/** Two lines: what went to Home Assistant and what came back as new. */
@Composable
private fun syncText(s: LoadState.Synced): String {
    val pushed = pluralStringResource(
        R.plurals.ha_state_synced_pushed, s.sessions, s.sessions, s.habits, s.heads,
    )
    val pulled = pluralStringResource(
        R.plurals.ha_state_synced_pulled, s.importedSessions + s.importedHabits,
        s.importedSessions, s.importedHabits,
    )
    return pushed + "\n" + pulled
}

@Composable
private fun failureText(failed: LoadState.Failed): String = when (failed.reason) {
    FailureReason.NOT_CONFIGURED -> stringResource(R.string.error_not_configured)
    FailureReason.NETWORK -> stringResource(R.string.error_network, failed.detail.orEmpty())
}
