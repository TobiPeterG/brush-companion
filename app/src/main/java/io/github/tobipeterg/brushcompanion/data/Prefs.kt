package io.github.tobipeterg.brushcompanion.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Small SharedPreferences wrapper for pairing and HA connection settings.
 * The HA token is stored only in [SecretCipher] encrypted form; plaintext
 * never reaches the preferences file.
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("brush_companion", Context.MODE_PRIVATE)

    var deviceAddress: String?
        get() = sp.getString(KEY_ADDRESS, null)
        set(v) = sp.edit { putString(KEY_ADDRESS, v) }

    var deviceName: String?
        get() = sp.getString(KEY_NAME, null)
        set(v) = sp.edit { putString(KEY_NAME, v) }

    var pairedAt: Long
        get() = sp.getLong(KEY_PAIRED_AT, 0)
        set(v) = sp.edit { putLong(KEY_PAIRED_AT, v) }

    var haUrl: String?
        get() = sp.getString(KEY_HA_URL, null)
        set(v) = sp.edit { putString(KEY_HA_URL, v) }

    /** Writes the token encrypted; a null value clears it. */
    var haToken: String?
        get() = SecretCipher.decrypt(sp.getString(KEY_HA_TOKEN, null))
        set(v) = sp.edit {
            if (v.isNullOrEmpty()) remove(KEY_HA_TOKEN)
            else putString(KEY_HA_TOKEN, SecretCipher.encrypt(v))
        }

    /** Remembered so the notification permission is asked once, not at every start. */
    var notificationPermissionAsked: Boolean
        get() = sp.getBoolean(KEY_NOTIF_ASKED, false)
        set(v) = sp.edit { putBoolean(KEY_NOTIF_ASKED, v) }

    /** Habits the user wants to track; all three by default. */
    var enabledHabits: Set<String>
        get() = sp.getString(KEY_HABITS, null)?.split(',')?.filter { it.isNotEmpty() }?.toSet()
            ?: DEFAULT_HABITS
        set(v) = sp.edit { putString(KEY_HABITS, v.joinToString(",")) }

    /** Brushing sessions per day the user aims for. */
    var dailyBrushGoal: Int
        get() = sp.getInt(KEY_DAILY_GOAL, 2)
        set(v) = sp.edit { putInt(KEY_DAILY_GOAL, v.coerceIn(1, 4)) }

    /** Minimum length of a session in seconds the user aims for. */
    var minSessionSeconds: Int
        get() = sp.getInt(KEY_MIN_SESSION, 120)
        set(v) = sp.edit { putInt(KEY_MIN_SESSION, v) }

    /**
     * Hour at which the "brushing day" starts (0 = midnight). A session at
     * 00:30 still counts for the previous day when this is e.g. 4.
     */
    var dayStartHour: Int
        get() = sp.getInt(KEY_DAY_START, DEFAULT_DAY_START_HOUR).coerceIn(0, 23)
        set(v) = sp.edit { putInt(KEY_DAY_START, v.coerceIn(0, 23)) }

    var haBannerDismissed: Boolean
        get() = sp.getBoolean(KEY_HA_DISMISSED, false)
        set(v) = sp.edit { putBoolean(KEY_HA_DISMISSED, v) }

    /**
     * JSON snapshot of the last known device state (see BrushState.toSnapshotJson),
     * so the home screen still shows model, counters, selected mode etc. after
     * the process was killed and the brush is not connected.
     */
    var lastDeviceState: String?
        get() = sp.getString(KEY_LAST_STATE, null)
        set(v) = sp.edit {
            if (v == null) remove(KEY_LAST_STATE) else putString(KEY_LAST_STATE, v)
        }

    val hasDevice: Boolean get() = !deviceAddress.isNullOrEmpty()
    val hasHa: Boolean get() = !haUrl.isNullOrEmpty() && !haToken.isNullOrEmpty()

    companion object {
        private const val KEY_ADDRESS = "device_address"
        private const val KEY_NAME = "device_name"
        private const val KEY_PAIRED_AT = "paired_at"
        private const val KEY_HA_URL = "ha_url"
        private const val KEY_HA_TOKEN = "ha_token"
        private const val KEY_HA_DISMISSED = "ha_banner_dismissed"
        private const val KEY_NOTIF_ASKED = "notification_permission_asked"
        private const val KEY_HABITS = "enabled_habits"
        private const val KEY_DAILY_GOAL = "daily_brush_goal"
        private const val KEY_MIN_SESSION = "min_session_seconds"
        private const val KEY_DAY_START = "day_start_hour"
        private const val KEY_LAST_STATE = "last_device_state"
        private val DEFAULT_HABITS: Set<String> = Habits.all.toSet()
        /** Late-night brushing counts for the previous day until 04:00. */
        const val DEFAULT_DAY_START_HOUR = 4
    }
}
