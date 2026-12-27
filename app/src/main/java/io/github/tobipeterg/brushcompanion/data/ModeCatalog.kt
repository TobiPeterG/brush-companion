package io.github.tobipeterg.brushcompanion.data

import android.content.Context
import io.github.tobipeterg.brushcompanion.R

/**
 * Maps the protocol's mode and intensity string keys to string resources.
 * Kept in one place so the Compose labels (ui/home/Labels.kt) and the plain
 * context lookups (notifications) stay in sync; a new mode needs one entry
 * here and the strings.
 */
object ModeCatalog {

    fun modeNameRes(mode: String): Int? = when (mode) {
        "clean" -> R.string.mode_clean
        "white_plus" -> R.string.mode_white_plus
        "gum_health" -> R.string.mode_gum_health
        "deep_clean_plus" -> R.string.mode_deep_clean_plus
        "sensitive" -> R.string.mode_sensitive
        "tongue_care" -> R.string.mode_tongue_care
        else -> null
    }

    fun intensityNameRes(intensity: String): Int? = when (intensity) {
        "low" -> R.string.intensity_low
        "medium" -> R.string.intensity_medium
        "high" -> R.string.intensity_high
        else -> null
    }

    /** Localized mode name, or the raw key when the mode is unknown. */
    fun modeLabel(context: Context, mode: String): String =
        modeNameRes(mode)?.let { context.getString(it) } ?: mode
}
