package io.github.tobipeterg.brushcompanion.ui.nav

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.tobipeterg.brushcompanion.BuildConfig
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ui.AppViewModel
import io.github.tobipeterg.brushcompanion.ui.HomeScreen
import io.github.tobipeterg.brushcompanion.ui.analytics.AnalyticsScreen
import io.github.tobipeterg.brushcompanion.ui.settings.AboutScreen
import io.github.tobipeterg.brushcompanion.ui.settings.DebugScreen
import io.github.tobipeterg.brushcompanion.ui.settings.GoalsScreen
import io.github.tobipeterg.brushcompanion.ui.settings.PermissionsScreen
import io.github.tobipeterg.brushcompanion.ui.settings.HaSettingsScreen
import io.github.tobipeterg.brushcompanion.ui.settings.PairedDeviceScreen
import io.github.tobipeterg.brushcompanion.ui.settings.SettingsScreen
import io.github.tobipeterg.brushcompanion.ui.tips.TipsScreen

/** Bottom navigation entry of the main tabs. */
data class Tab(val route: String, val label: Int, val icon: Int)

@Composable
fun AppNavHost(vm: AppViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    // A pairing link (QR scan with the phone camera) opens the Home Assistant
    // settings page, so the connection result is visible there.
    val openHa by vm.openHaSettings.collectAsStateWithLifecycle()
    LaunchedEffect(openHa) {
        if (openHa) {
            nav.navigate(Routes.SETTINGS_HA) { launchSingleTop = true }
            vm.consumeOpenHaSettings()
        }
    }

    val tabs = listOf(
        Tab(Routes.HOME, R.string.tab_home, R.drawable.ic_home),
        Tab(Routes.ANALYTICS, R.string.tab_analytics, R.drawable.ic_analytics),
        Tab(Routes.TIPS, R.string.tab_tips, R.drawable.ic_tips),
    )
    val showBottomBar = currentRoute in tabs.map { it.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { nav.navigateTab(tab.route) },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            composable(Routes.HOME) { HomeScreen(vm = vm, nav = nav) }
            composable(Routes.ANALYTICS) { AnalyticsScreen(vm = vm) }
            composable(Routes.TIPS) { TipsScreen(vm = vm) }
            composable(Routes.SETTINGS) { SettingsScreen(vm = vm, nav = nav) }
            composable(Routes.SETTINGS_DEVICE) { PairedDeviceScreen(vm = vm, nav = nav) }
            composable(Routes.SETTINGS_GOALS) { GoalsScreen(vm = vm, nav = nav) }
            composable(Routes.SETTINGS_PERMISSIONS) { PermissionsScreen(nav = nav) }
            composable(Routes.SETTINGS_HA) { HaSettingsScreen(vm = vm, nav = nav) }
            composable(Routes.SETTINGS_ABOUT) { AboutScreen(nav = nav) }
            if (BuildConfig.DEBUG) {
                composable(Routes.SETTINGS_DEBUG) { DebugScreen(nav = nav) }
            }
        }
    }
}

/** Tab switch: keep one copy per tab and restore the tab's own stack. */
fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
