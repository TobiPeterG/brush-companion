package io.github.tobipeterg.brushcompanion.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavHostController
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ble.CompanionChooser
import io.github.tobipeterg.brushcompanion.ble.CompanionPairing

/**
 * Lists every permission the app declares or asks for at runtime, whether it
 * is currently granted and what it is needed for. Status is re-evaluated on
 * resume, so returning from the system settings updates the page.
 */
@Composable
fun PermissionsScreen(nav: NavHostController) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var companionError by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        tick++
        // The system chooser is an activity: when the user comes back (or the
        // chooser result arrives late), the wakeup scan has to be re-armed.
        CompanionChooser.resume(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { tick++ }
    val companionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) {
        CompanionChooser.resume(context)
        tick++
    }

    val scan = remember(tick) { granted(context, Manifest.permission.BLUETOOTH_SCAN) }
    val connect = remember(tick) { granted(context, Manifest.permission.BLUETOOTH_CONNECT) }
    val camera = remember(tick) { granted(context, Manifest.permission.CAMERA) }
    val notifications = remember(tick) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            granted(context, Manifest.permission.POST_NOTIFICATIONS)
    }
    val companion = remember(tick) { CompanionPairing.hasAssociation(context) }
    val internet = remember(tick) { granted(context, Manifest.permission.INTERNET) }
    val foreground = remember(tick) {
        granted(context, Manifest.permission.FOREGROUND_SERVICE) &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
                granted(context, Manifest.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE))
    }
    val boot = remember(tick) { granted(context, Manifest.permission.RECEIVE_BOOT_COMPLETED) }

    SubScreen(title = stringResource(R.string.settings_permissions), nav = nav) {

        SettingsSection(stringResource(R.string.perm_section_runtime)) {
            PermissionRow(
                title = stringResource(R.string.perm_bluetooth_scan_title),
                purpose = stringResource(R.string.perm_bluetooth_scan_purpose),
                granted = scan,
                actionLabel = stringResource(R.string.perm_grant),
                onAction = { permissionLauncher.launch(Manifest.permission.BLUETOOTH_SCAN) },
            )
            PermissionRow(
                title = stringResource(R.string.perm_bluetooth_connect_title),
                purpose = stringResource(R.string.perm_bluetooth_connect_purpose),
                granted = connect,
                actionLabel = stringResource(R.string.perm_grant),
                onAction = { permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) },
            )
            PermissionRow(
                title = stringResource(R.string.perm_camera_title),
                purpose = stringResource(R.string.perm_camera_purpose),
                granted = camera,
                actionLabel = stringResource(R.string.perm_grant),
                onAction = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionRow(
                    title = stringResource(R.string.perm_notifications_title),
                    purpose = stringResource(R.string.perm_notifications_purpose),
                    granted = notifications,
                    actionLabel = stringResource(R.string.perm_grant),
                    onAction = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                )
            }
            PermissionRow(
                title = stringResource(R.string.perm_companion_title),
                purpose = stringResource(R.string.perm_companion_purpose),
                granted = companion,
                actionLabel = stringResource(R.string.perm_companion_action),
                onAction = {
                    companionError = false
                    // The system chooser has to see the brush advertise.
                    CompanionChooser.associate(
                        context,
                        onChooser = { sender ->
                            companionLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        },
                        onResult = { ok ->
                            companionError = !ok
                            tick++
                        },
                    )
                },
            )
            if (companionError) {
                Text(
                    stringResource(R.string.perm_companion_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        SettingsSection(stringResource(R.string.perm_section_install)) {
            PermissionRow(
                title = stringResource(R.string.perm_internet_title),
                purpose = stringResource(R.string.perm_internet_purpose),
                granted = internet,
            )
            PermissionRow(
                title = stringResource(R.string.perm_foreground_title),
                purpose = stringResource(R.string.perm_foreground_purpose),
                granted = foreground,
            )
            PermissionRow(
                title = stringResource(R.string.perm_boot_title),
                purpose = stringResource(R.string.perm_boot_purpose),
                granted = boot,
            )
        }

        Text(
            stringResource(R.string.perm_notes_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        "package:${context.packageName}".toUri(),
                    )
                )
            },
        ) {
            Text(stringResource(R.string.perm_open_system_settings))
        }

        SettingsSection(stringResource(R.string.perm_notes_title)) {
            Text(
                stringResource(R.string.perm_notes_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun granted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

@Composable
private fun PermissionRow(
    title: String,
    purpose: String,
    granted: Boolean,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            StatusPill(granted)
        }
        Text(
            purpose,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!granted && actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(0.dp)) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun StatusPill(granted: Boolean) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (granted) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.errorContainer,
    ) {
        Text(
            stringResource(if (granted) R.string.perm_granted else R.string.perm_not_granted),
            fontSize = 11.sp,
            color = if (granted) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
