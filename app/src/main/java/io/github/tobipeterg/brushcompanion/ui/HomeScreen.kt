package io.github.tobipeterg.brushcompanion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.navigation.NavHostController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ui.home.BatteryCard
import io.github.tobipeterg.brushcompanion.ui.home.BrushHeadCard
import io.github.tobipeterg.brushcompanion.ui.home.DeviceInfoCard
import io.github.tobipeterg.brushcompanion.ui.home.HaBanner
import io.github.tobipeterg.brushcompanion.ui.home.HabitsSection
import io.github.tobipeterg.brushcompanion.ui.home.HomeHeader
import io.github.tobipeterg.brushcompanion.ui.home.InsightsSection
import io.github.tobipeterg.brushcompanion.ui.home.Last7Chart
import io.github.tobipeterg.brushcompanion.ui.home.LiveStatusCard
import io.github.tobipeterg.brushcompanion.ui.home.SectionTitle
import io.github.tobipeterg.brushcompanion.ui.home.SessionRow
import io.github.tobipeterg.brushcompanion.ui.home.SessionWeekNav
import io.github.tobipeterg.brushcompanion.ui.home.StatsRow
import io.github.tobipeterg.brushcompanion.ui.home.TipOfDayCard
import io.github.tobipeterg.brushcompanion.data.DeviceFamilies
import io.github.tobipeterg.brushcompanion.data.tipOfTheDay
import io.github.tobipeterg.brushcompanion.ui.nav.Routes

@Composable
fun HomeScreen(vm: AppViewModel, nav: NavHostController) {
    val state by vm.brushState.collectAsStateWithLifecycle()
    val home by vm.homeData.collectAsStateWithLifecycle()
    val week by vm.weekView.collectAsStateWithLifecycle()
    val showBanner by vm.showHaBanner.collectAsStateWithLifecycle()
    val deviceName by vm.deviceName.collectAsStateWithLifecycle()
    val historyState by vm.historyState.collectAsStateWithLifecycle()
    val battery by vm.batteryForecast.collectAsStateWithLifecycle()
    val today by vm.currentDay.collectAsStateWithLifecycle()

    // Start at the current week every time the screen is opened.
    DisposableEffect(Unit) { onDispose { vm.resetWeek() } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { HomeHeader(deviceName = deviceName, onOpenSettings = { nav.navigate(Routes.SETTINGS) }) }

        if (showBanner) {
            item { HaBanner(onConnect = { nav.navigate(Routes.SETTINGS_HA) }, onIgnore = { vm.dismissHaBanner() }) }
        } else {
            val tip = tipOfTheDay(
                DeviceFamilies.allTips(DeviceFamilies.forModel(state.model)),
                today,
            )
            if (tip != null) {
                item { TipOfDayCard(tip = tip) }
            }
        }

        item { LiveStatusCard(state = state) }
        item { BatteryCard(battery) }
        item { BrushHeadCard(state = state, home = home) }
        item { StatsRow(home) }
        item { Last7Chart(home) }
        item { InsightsSection(home, state) }
        item { HabitsSection(home, onToggle = { vm.toggleHabit(it) }) }

        item { SectionTitle(stringResource(R.string.recent_sessions)) }
        item {
            SessionWeekNav(
                week = week,
                onNewer = { vm.showNewerWeek() },
                onOlder = { vm.showOlderWeek() },
            )
        }
        if (week.sessions.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.no_sessions_in_week),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                )
            }
        } else {
            items(week.sessions, key = { it.key }) { session ->
                SessionRow(
                    session,
                    onIgnore = { vm.ignoreSession(session.key) },
                    onRestore = { vm.restoreSession(session.key) },
                )
            }
        }

        item {
            DeviceInfoCard(
                state = state,
                historyState = historyState,
                onLoadHistory = { vm.loadHistory() },
            )
        }
    }
}
