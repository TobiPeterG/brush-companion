package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.data.BrushHeadType
import io.github.tobipeterg.brushcompanion.data.Habits
import io.github.tobipeterg.brushcompanion.data.ModeCatalog

/**
 * Localized labels for the protocol string keys and enum values. One source
 * for every screen, notification and chart, so a new mode or habit only
 * needs an entry here plus the string resources.
 */

@Composable
internal fun handleStateLabel(state: BrushState): String {
    // The handle state is live data from the link. Without a connection the
    // last known value (charging, standby, paused, ...) is stale and must not
    // be shown as if it were the current state of the brush.
    if (!state.connected) return stringResource(R.string.value_unknown)
    if (state.isBrushing) return stringResource(R.string.handle_state_brushing)
    return when (state.brushingState) {
        "pause" -> stringResource(R.string.handle_state_paused)
        "session_complete" -> stringResource(R.string.handle_state_complete)
        "session_aborted" -> stringResource(R.string.handle_state_aborted)
        else -> when (state.handleState) {
            "off" -> stringResource(R.string.handle_state_off)
            "standby" -> stringResource(R.string.handle_state_standby)
            "run" -> stringResource(R.string.handle_state_run)
            "charge" -> stringResource(R.string.handle_state_charge)
            "shutdown" -> stringResource(R.string.handle_state_shutdown)
            else -> if (state.connected) stringResource(R.string.handle_state_standby)
            else stringResource(R.string.value_unknown)
        }
    }
}

@Composable
internal fun modeLabel(mode: String?): String? =
    mode?.let { ModeCatalog.modeNameRes(it)?.let { res -> stringResource(res) } }

@Composable
internal fun intensityLabel(intensity: String?): String? =
    intensity?.let { ModeCatalog.intensityNameRes(it)?.let { res -> stringResource(res) } }

@Composable
internal fun brushHeadTypeLabel(type: BrushHeadType): String = when (type) {
    BrushHeadType.ADAPTIVE_CLEAN -> stringResource(R.string.brushhead_type_adaptive_clean)
    BrushHeadType.ADAPTIVE_WHITE -> stringResource(R.string.brushhead_type_adaptive_white)
    BrushHeadType.ADAPTIVE_GUMS -> stringResource(R.string.brushhead_type_adaptive_gums)
    BrushHeadType.TONGUE_CLEAN -> stringResource(R.string.brushhead_type_tongue_clean)
    BrushHeadType.PREMIUM_ALL_IN_ONE -> stringResource(R.string.brushhead_type_premium_all_in_one)
    BrushHeadType.SENSITIVE -> stringResource(R.string.brushhead_type_sensitive)
    BrushHeadType.NON_RFID -> stringResource(R.string.brushhead_type_non_rfid)
}

@Composable
internal fun pressureAlarmLabel(alarm: String?): String = when (alarm) {
    "too_high" -> stringResource(R.string.pressure_too_high)
    "optimal" -> stringResource(R.string.pressure_optimal)
    else -> stringResource(R.string.pressure_ok)
}

/** Label of a tracked habit id (floss, mouthwash, interdental). */
@Composable
internal fun habitLabel(id: String): String = when (id) {
    Habits.FLOSS -> stringResource(R.string.habit_floss)
    Habits.MOUTHWASH -> stringResource(R.string.habit_mouthwash)
    Habits.INTERDENTAL -> stringResource(R.string.habit_interdental)
    else -> id
}
