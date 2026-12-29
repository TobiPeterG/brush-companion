package io.github.tobipeterg.brushcompanion

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import io.github.tobipeterg.brushcompanion.ble.BleWakeup
import io.github.tobipeterg.brushcompanion.ble.CompanionChooser
import io.github.tobipeterg.brushcompanion.ha.PairLink
import io.github.tobipeterg.brushcompanion.ui.AppViewModel
import io.github.tobipeterg.brushcompanion.ui.nav.AppNavHost
import io.github.tobipeterg.brushcompanion.ui.PairingScreen
import io.github.tobipeterg.brushcompanion.ui.BrushTheme

class MainActivity : ComponentActivity() {
    private lateinit var vm: AppViewModel

    private val notifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onResume() {
        super.onResume()
        // The companion-device chooser is an activity: when it returns (and on
        // every other return to the app) the wakeup scan has to be re-armed.
        // This lives on the activity rather than on a screen because the
        // screen that launched the chooser (PairingScreen) can leave
        // composition as soon as the device is saved (see CompanionChooser).
        CompanionChooser.resume(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePairIntent(intent)
    }

    private fun handlePairIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val link = PairLink.parse(intent.dataString) ?: return
        vm.saveHaFromLink(link)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vm = ViewModelProvider(this)[AppViewModel::class.java]

        val prefs = (application as BrushCompanionApp).prefs
        if (prefs.hasDevice) {
            // Re-arm the background scan that wakes the app when the brush advertises.
            BleWakeup.register(this)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED &&
            !prefs.notificationPermissionAsked
        ) {
            prefs.notificationPermissionAsked = true
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        handlePairIntent(intent)

        setContent {
            BrushTheme {
                val paired by vm.paired.collectAsStateWithLifecycle()
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    if (!paired) {
                        PairingScreen(vm = vm)
                    } else {
                        AppNavHost(vm = vm)
                    }
                }
            }
        }
    }
}
