package io.github.tobipeterg.brushcompanion.data

import io.github.tobipeterg.brushcompanion.ble.BleLog

/**
 * Builds the plain-text report the copy button puts into the clipboard:
 * the last crash (full text) followed by the raw BLE log. Pure, so the
 * format is covered by a unit test.
 */
fun buildDebugReport(crash: String?, entries: List<BleLog.Entry>, now: Long = System.currentTimeMillis()): String =
    buildString {
        appendLine("Brush Companion debug report")
        appendLine("time: ${java.time.Instant.ofEpochMilli(now)}")
        appendLine()
        appendLine("== Last crash ==")
        if (crash.isNullOrBlank()) {
            appendLine("(none recorded)")
        } else {
            append(crash.trimEnd()).appendLine()
        }
        appendLine()
        appendLine("== Raw BLE log ==")
        if (entries.isEmpty()) {
            appendLine("(empty)")
        } else {
            entries.sortedBy { it.name }.forEach { e ->
                appendLine("${e.name} [${e.short}] x${e.count}  ${e.hex}")
            }
        }
    }
