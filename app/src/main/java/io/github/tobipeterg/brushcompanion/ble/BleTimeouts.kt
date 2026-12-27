package io.github.tobipeterg.brushcompanion.ble

/**
 * Timing parameters of the classic protocol. Defaults are tuned for the
 * HX991W but are centralised so they can be adjusted after first contact
 * with real hardware (or overridden in tests).
 */
data class BleTimeouts(
    /** Scan used while pairing. */
    val scanMs: Long = 15_000,
    val connectMs: Long = 20_000,
    val discoverMs: Long = 15_000,
    val bondMs: Long = 15_000,
    val readMs: Long = 5_000,
    val writeMs: Long = 5_000,
    val cccdMs: Long = 4_000,
    val recordTransferMs: Long = 8_000,
    val accelCalibrationMs: Long = 1_500,
    val headRescanDelayMs: Long = 1_200,
    /** Delays between retries when the head tag was not read at connect time. */
    val headProbeDelaysMs: List<Long> = listOf(5_000, 10_000),
    /** Upper bound on stored sessions fetched per backfill run. */
    val backfillMax: Int = 5,
)

/** Default tuning used by the app. */
val DefaultBleTimeouts = BleTimeouts()
