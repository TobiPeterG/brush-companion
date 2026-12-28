package io.github.tobipeterg.brushcompanion.data

import org.json.JSONObject

/**
 * Null-safe JSON readers shared by the models and the device snapshot.
 * org.json's optX methods return defaults (0, "", "") for missing or null
 * keys, which cannot be told apart from a real zero or empty value; these
 * return null instead. A string that is literally "null" (written by older
 * builds that put the Java null into JSONObject) also counts as absent.
 */
internal fun JSONObject.optStringOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key).takeIf { it.isNotEmpty() && it != "null" }
}

internal fun JSONObject.optIntOrNull(key: String): Int? =
    if (!has(key) || isNull(key)) null else optInt(key)

internal fun JSONObject.optLongOrNull(key: String): Long? =
    if (!has(key) || isNull(key)) null else optLong(key)

internal fun JSONObject.optDoubleOrNull(key: String): Double? =
    if (!has(key) || isNull(key)) null else optDouble(key)
