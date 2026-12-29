package io.github.tobipeterg.brushcompanion.ble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.tobipeterg.brushcompanion.MainActivity
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.data.ModeCatalog

/**
 * Notification handling of [BrushService]. Two channels:
 *  - "brush_service" (low): the foreground notification shown while the
 *    service is connected to the brush.
 *  - "brushing" (low, silent): a live progress notification shown while a
 *    brushing session is running (time left, mode, pressure).
 */
object BrushNotifications {
    const val CHANNEL_SERVICE = "brush_service"
    const val CHANNEL_BRUSHING = "brushing"
    const val NOTIF_SERVICE = 1
    const val NOTIF_BRUSHING = 2

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_SERVICE) == null) {
            val ch = NotificationChannel(
                CHANNEL_SERVICE,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            ch.description = context.getString(R.string.notif_channel_desc)
            nm.createNotificationChannel(ch)
        }
        if (nm.getNotificationChannel(CHANNEL_BRUSHING) == null) {
            val ch = NotificationChannel(
                CHANNEL_BRUSHING,
                context.getString(R.string.notif_brushing_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            ch.description = context.getString(R.string.notif_brushing_channel_desc)
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
    }

    private fun contentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** Foreground notification of the service: connected state and key info. */
    fun serviceNotification(context: Context, state: BrushState): Notification {
        val text = buildString {
            when {
                state.connected -> {
                    append(context.getString(R.string.status_connected))
                    state.battery?.let { append(" · ").append(context.getString(R.string.notif_battery, it)) }
                    state.brushHeadSessionsLeft?.let {
                        append(" · ").append(context.resources.getQuantityString(R.plurals.notif_head_left, it, it))
                    }
                }
                state.connecting -> append(context.getString(R.string.status_connecting))
                else -> append(context.getString(R.string.status_disconnected))
            }
        }
        return Notification.Builder(context, CHANNEL_SERVICE)
            .setContentTitle(context.getString(R.string.notif_title))
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentIntent(contentIntent(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    /** Live brushing notification: seconds left, progress bar, mode and pressure. */
    fun brushingNotification(context: Context, state: BrushState): Notification {
        val elapsed = state.brushingTime ?: 0
        val routine = (state.routineLength ?: 120).coerceAtLeast(1)
        val remaining = (routine - elapsed).coerceAtLeast(0)
        val text = buildString {
            state.mode?.let { append(ModeCatalog.modeLabel(context, it)).append(" · ") }
            state.pressureAlarm?.let { alarm ->
                if (alarm == "too_high") append(context.getString(R.string.pressure_too_high)).append(" · ")
            }
            append(context.getString(R.string.notif_remaining, remaining / 60, remaining % 60))
        }
        return Notification.Builder(context, CHANNEL_BRUSHING)
            .setContentTitle(context.getString(R.string.notif_brushing_title))
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentIntent(contentIntent(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(routine, elapsed, false)
            .build()
    }
}
