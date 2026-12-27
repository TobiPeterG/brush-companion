package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.data.isDated
import io.github.tobipeterg.brushcompanion.ui.HistoryState
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun DeviceInfoCard(
    state: BrushState,
    historyState: HistoryState,
    onLoadHistory: () -> Unit,
) {
    if (!state.connected && state.model == null) return
    AppCard {
        Text(stringResource(R.string.device_title), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        val rows = mutableListOf<Pair<String, String>>()
        state.model?.let { rows += stringResource(R.string.device_model) to it }
        state.serial?.let { rows += stringResource(R.string.device_serial) to it }
        state.firmware?.let { rows += stringResource(R.string.device_firmware) to it }
        state.hardware?.let { rows += stringResource(R.string.device_hardware) to it }
        state.manufacturer?.let { rows += stringResource(R.string.device_manufacturer) to it }
        state.motorRuntime?.let {
            rows += stringResource(R.string.motor_runtime) to runtimeText(it)
        }
        state.sessionCount?.let { rows += stringResource(R.string.session_counter) to it.toString() }
        state.handleTime?.let {
            rows += stringResource(R.string.handle_clock) to
                if (isDated(it)) Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault())
                    .toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
                else stringResource(R.string.handle_clock_unset)
        }
        state.quadPacerSegment?.let { rows += stringResource(R.string.device_quadpacer) to it.toString() }
        state.easyStartStage?.let { rows += stringResource(R.string.device_easy_start) to it.toString() }
        state.errorPersistent?.let {
            rows += stringResource(R.string.device_errors) to
                if (it == 0L) stringResource(R.string.device_errors_none)
                else stringResource(R.string.device_errors_persistent, it)
        }
        state.settingsBitmask?.let { bits ->
            val items = listOf(
                0x1000L to stringResource(R.string.settings_adaptive),
                0x0800L to stringResource(R.string.settings_scrubbing),
                0x0200L to stringResource(R.string.settings_pressure_feedback),
            ).filter { (bit, _) -> bits and bit != 0L }.map { it.second }
            if (items.isNotEmpty()) rows += stringResource(R.string.device_settings) to items.joinToString(", ")
        }
        if (state.pressureAlarm != null) {
            rows += stringResource(R.string.pressure_live) to stringResource(
                R.string.pressure_live_value,
                pressureAlarmLabel(state.pressureAlarm),
                stringResource(R.string.pressure_session_time, state.pressureSecondsCurrent),
            )
        }
        state.temperature?.let {
            rows += stringResource(R.string.temperature_label) to
                stringResource(R.string.temperature_celsius, it)
        }
        if (state.gyroActive) {
            val rest = state.restAccelMagnitude
            val aMag = state.accelMagnitude
            val line = buildString {
                if (aMag != null) append("|a| %.0f".format(Locale.ROOT, aMag))
                if (rest != null && rest > 0f && aMag != null) {
                    append(" (%.2f g)".format(Locale.ROOT, aMag / rest))
                }
                state.gyroMagnitude?.let { append("  |ω| %.0f".format(Locale.ROOT, it)) }
                state.accelX?.let {
                    append("  x,y,z %d %d %d".format(Locale.ROOT, it, state.accelY ?: 0, state.accelZ ?: 0))
                }
            }
            rows += stringResource(R.string.imu_label) to line
            if (rest != null) {
                rows += stringResource(R.string.imu_rest) to rest.roundToInt().toString()
            }
        }
        rows.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                Text(
                    k,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(v, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        val loading = historyState is HistoryState.Loading
        OutlinedButton(enabled = !loading, onClick = onLoadHistory) {
            if (loading) Text(stringResource(R.string.history_loading))
            else Text(stringResource(R.string.history_load))
        }
        when (historyState) {
            is HistoryState.Loaded -> Text(
                pluralStringResource(R.plurals.history_loaded, historyState.added, historyState.added),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is HistoryState.ServiceNotRunning -> Text(
                stringResource(R.string.error_service_not_running),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.error,
            )
            else -> {}
        }
}
}
