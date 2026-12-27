package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tobipeterg.brushcompanion.R

/** Locale-aware duration: "2 min 5 s" / "45 s". */
@Composable
internal fun durationText(seconds: Int): String =
    if (seconds >= 60) {
        stringResource(R.string.duration_min_s, seconds / 60, seconds % 60)
    } else {
        stringResource(R.string.duration_s, seconds)
    }

/** Locale-aware runtime: "12 h 5 min". */
@Composable
internal fun runtimeText(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return stringResource(R.string.runtime_h_min, h, m)
}
