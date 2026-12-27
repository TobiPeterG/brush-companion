package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.tobipeterg.brushcompanion.ble.BrushingInfo
import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.ble.HeadInfo
import io.github.tobipeterg.brushcompanion.ble.DeviceInfo
import io.github.tobipeterg.brushcompanion.ble.LinkState
import io.github.tobipeterg.brushcompanion.ble.LiveMetrics
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.computeStats
import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.ui.HomeData
import io.github.tobipeterg.brushcompanion.ui.HistoryState
import io.github.tobipeterg.brushcompanion.ui.BrushTheme
import java.time.LocalDate
import java.time.ZoneId

/** Shared fake data so previews do not depend on a device or a store. */
private object PreviewData {
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now()
    private val sessions = listOf(
        Session("k1", 10, today.atTime(7, 30).atZone(zone).toInstant().toEpochMilli(), 120, 120, "clean", "high"),
        Session("k2", 11, today.atTime(20, 5).atZone(zone).toInstant().toEpochMilli(), 95, 120, "gum_health", "low"),
        Session(
            "k3", 12, today.minusDays(1).atTime(8, 0).atZone(zone).toInstant().toEpochMilli(),
            120, 120, "white_plus", "medium", pressureSeconds = 12.5,
        ),
    )

    val home = HomeData(
        sessions = sessions,
        stats = computeStats(sessions, today, zone),
        todayDone = setOf("floss"),
        heads = listOf(
            BrushHead(
                serial = "AA:BB:CC:DD:EE:FF:01",
                type = "adaptive_clean",
                usageSeconds = 5000,
                limitSeconds = 21600,
                lastSeen = System.currentTimeMillis(),
            ),
        ),
    )

    val brushing = BrushState(
        link = LinkState(connected = true, deviceName = "Philips Sonicare"),
        device = DeviceInfo(model = "HX991X"),
        brushing = BrushingInfo(
            handleState = "run", brushingState = "on", mode = "clean",
            intensity = "high", brushingTime = 42, routineLength = 120, battery = 80,
        ),
        head = HeadInfo(
            serial = "AA:BB:CC:DD:EE:FF:01", type = "adaptive_clean",
            limit = 21600, usage = 5000, wear = 23f, sessionsLeft = 138,
        ),
        live = LiveMetrics(pressure = 250, pressureAlarm = "optimal", temperature = 36.5f),
    )

    val idle = BrushState(
        link = LinkState(connected = true, deviceName = "Philips Sonicare"),
        device = DeviceInfo(model = "HX991X", serial = "ABC123", firmware = "1.2.3"),
        brushing = BrushingInfo(handleState = "standby", mode = "clean", intensity = "high", routineLength = 120),
    )
}

@Preview(showBackground = true, name = "Live status (brushing)")
@Composable
private fun PreviewLiveStatus() {
    BrushTheme { LiveStatusCard(PreviewData.brushing) }
}

@Preview(showBackground = true, name = "Live status (idle)")
@Composable
private fun PreviewLiveStatusIdle() {
    BrushTheme { LiveStatusCard(PreviewData.idle) }
}

@Preview(showBackground = true, name = "Brush head")
@Composable
private fun PreviewBrushHead() {
    BrushTheme { BrushHeadCard(PreviewData.brushing, PreviewData.home) }
}

@Preview(showBackground = true, name = "Stats")
@Composable
private fun PreviewStats() {
    BrushTheme { StatsRow(PreviewData.home) }
}

@Preview(showBackground = true, name = "Insights")
@Composable
private fun PreviewInsights() {
    BrushTheme { InsightsSection(PreviewData.home, PreviewData.brushing) }
}

@Preview(showBackground = true, name = "Habits")
@Composable
private fun PreviewHabits() {
    BrushTheme { HabitsSection(PreviewData.home, onToggle = {}) }
}

@Preview(showBackground = true, name = "Device info")
@Composable
private fun PreviewDeviceInfo() {
    BrushTheme {
        DeviceInfoCard(
            state = PreviewData.idle,
            historyState = HistoryState.Loaded(2),
            onLoadHistory = {},
        )
    }
}

@Preview(showBackground = true, name = "Header + banner")
@Composable
private fun PreviewHeader() {
    BrushTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeHeader(deviceName = "Philips Sonicare", onOpenSettings = {})
            HaBanner(onConnect = {}, onIgnore = {})
        }
    }
}
