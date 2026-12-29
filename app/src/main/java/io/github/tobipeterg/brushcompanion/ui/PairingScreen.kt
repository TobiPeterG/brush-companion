package io.github.tobipeterg.brushcompanion.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ble.BrushProtocolFactory
import io.github.tobipeterg.brushcompanion.ble.CompanionChooser
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard
import kotlinx.coroutines.launch

@Composable
fun PairingScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { BrushProtocolFactory.create(context) }

    DisposableEffect(Unit) {
        onDispose { client.destroy() }
    }

    var hasPermissions by remember { mutableStateOf(hasBlePermissions(context)) }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    // The system chooser is an activity: re-arm the wakeup scan when the user
    // comes back from it (see CompanionChooser).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { CompanionChooser.resume(context) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions = hasBlePermissions(context)
        if (!hasPermissions) message = context.getString(R.string.permissions_needed)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(WindowInsets.safeDrawing.asPaddingValues())
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.pair_title),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            stringResource(R.string.pair_subtitle),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))

        AppCard(contentPadding = 16.dp) {
            Text(
                stringResource(R.string.pair_step_permissions),
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            if (hasPermissions) {
                Text(
                    stringResource(R.string.pair_granted),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Button(onClick = { launcher.launch(requiredPermissions()) }) {
                    Text(stringResource(R.string.pair_grant))
                }
            }
        }

        AppCard(contentPadding = 16.dp) {
            Text(
                stringResource(R.string.pair_step_scan),
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.pair_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.pair_bond_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = hasPermissions && !searching,
                onClick = {
                    searching = true
                    message = null
                    scope.launch {
                        message = pairBrush(context, client, vm) { searching = it }
                    }
                },
            ) {
                if (searching) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.pair_search))
                }
            }
            if (searching) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.pair_searching), fontSize = 12.sp)
            }
            message?.let { text ->
                Spacer(Modifier.height(8.dp))
                Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Scans for the brush, connects once to verify the pairing, stores the device
 * and asks for the Companion Device association that allows the wakeup scan
 * to start the service. Returns the message to show (null on success).
 */
private suspend fun pairBrush(
    context: Context,
    client: io.github.tobipeterg.brushcompanion.ble.BrushProtocol,
    vm: AppViewModel,
    onSearching: (Boolean) -> Unit,
): String? {
    try {
        val device = client.scan()
        if (device == null) return context.getString(R.string.pair_not_found)
        @Suppress("MissingPermission")
        val name = device.name ?: context.getString(R.string.app_name)
        val ok = client.connect(device.address)
        if (!ok) return context.getString(R.string.pair_failed)

        @Suppress("MissingPermission")
        val realName = device.name ?: name
        client.disconnect()
        vm.savePairedDevice(device.address, realName)
        // Grant the background-start exemption for the wakeup scan. The
        // system chooser has to see the brush advertise (see CompanionChooser).
        CompanionChooser.associate(
            context,
            onChooser = { launcher -> runCatching { launcher.sendIntent(context, 0, null, null, null) } },
            onResult = { },
        )
        return context.getString(R.string.pair_success, realName)
    } finally {
        onSearching(false)
    }
}

fun requiredPermissions(): Array<String> = arrayOf(
    Manifest.permission.BLUETOOTH_SCAN,
    Manifest.permission.BLUETOOTH_CONNECT,
)

fun hasBlePermissions(context: Context): Boolean = requiredPermissions().all {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}
