package io.github.tobipeterg.brushcompanion.ble

import java.util.UUID

/**
 * UUIDs of the Philips Sonicare "Classic GATT" protocol
 * (service 477ea600-a260-11e4-ae37-0002a5d5xxxx), as documented in the
 * philips_sonicare_ble project (docs/BLE_PROTOCOL.md). Pure constants.
 */
object Gatt {
    private const val P = "477ea600-a260-11e4-ae37-0002a5d5"
    fun u(short: String): UUID = UUID.fromString(P + short)

    val SVC_SONICARE: UUID = u("0001")
    val SVC_ROUTINE: UUID = u("0002")
    val SVC_STORAGE: UUID = u("0004")
    val SVC_SENSOR: UUID = u("0005")
    val SVC_BRUSHHEAD: UUID = u("0006")
    val SVC_DIAGNOSTIC: UUID = u("0007")
    val SVC_EXTENDED: UUID = u("0008")

    val SVC_BATTERY: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    val SVC_DEVICE_INFO: UUID = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    val CHAR_BATTERY: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
    val CHAR_MODEL: UUID = UUID.fromString("00002a24-0000-1000-8000-00805f9b34fb")
    val CHAR_SERIAL: UUID = UUID.fromString("00002a25-0000-1000-8000-00805f9b34fb")
    val CHAR_FIRMWARE: UUID = UUID.fromString("00002a26-0000-1000-8000-00805f9b34fb")
    val CHAR_HARDWARE: UUID = UUID.fromString("00002a27-0000-1000-8000-00805f9b34fb")
    val CHAR_SOFTWARE: UUID = UUID.fromString("00002a28-0000-1000-8000-00805f9b34fb")
    val CHAR_MANUFACTURER: UUID = UUID.fromString("00002a29-0000-1000-8000-00805f9b34fb")

    val CHAR_HANDLE_STATE: UUID = u("4010")
    val CHAR_AVAILABLE_ROUTINES: UUID = u("4020")
    val CHAR_AVAILABLE_ROUTINE_IDS: UUID = u("4022")
    val CHAR_MOTOR_RUNTIME: UUID = u("4040")
    val CHAR_HANDLE_TIME: UUID = u("4050")
    val CHAR_SESSION_ID: UUID = u("4070")
    val CHAR_BRUSHING_MODE: UUID = u("4080")
    val CHAR_BRUSHING_STATE: UUID = u("4082")
    val CHAR_BRUSHING_TIME: UUID = u("4090")
    val CHAR_ROUTINE_LENGTH: UUID = u("4091")
    val CHAR_QUADPACER_SEGMENT: UUID = u("40a0")
    val CHAR_INTENSITY: UUID = u("40b0")
    val CHAR_EASY_START_STAGE: UUID = u("40c0")

    val CHAR_LATEST_SESSION_ID: UUID = u("40d0")
    val CHAR_SESSION_COUNT: UUID = u("40d2")
    val CHAR_SESSION_TYPE: UUID = u("40d5")
    val CHAR_ACTIVE_SESSION_ID: UUID = u("40e0")
    val CHAR_SESSION_DATA: UUID = u("4100")
    val CHAR_SESSION_ACTION: UUID = u("4110")

    val CHAR_SENSOR_ENABLE: UUID = u("4120")
    val CHAR_SENSOR_DATA: UUID = u("4130")

    val CHAR_BRUSHHEAD_NFC_VERSION: UUID = u("4210")
    val CHAR_BRUSHHEAD_TYPE: UUID = u("4220")
    val CHAR_BRUSHHEAD_SERIAL: UUID = u("4230")
    val CHAR_BRUSHHEAD_DATE: UUID = u("4240")
    val CHAR_BRUSHHEAD_LIMIT: UUID = u("4280")
    val CHAR_BRUSHHEAD_USAGE: UUID = u("4290")
    val CHAR_BRUSHHEAD_PAYLOAD: UUID = u("42b0")
    val CHAR_BRUSHHEAD_RING_ID: UUID = u("42c0")

    val CHAR_ERROR_PERSISTENT: UUID = u("4310")
    val CHAR_ERROR_VOLATILE: UUID = u("4320")
    val CHAR_SETTINGS: UUID = u("4420")

    /**
     * Characteristics subscribed right after connecting. Subscriptions keep
     * the link alive; the stored-session trio (0x40e0/0x4100/0x4110) is
     * added on top of these while a session is being fetched.
     */
    val NOTIFY_CHARS: List<UUID> = listOf(
        CHAR_HANDLE_STATE,
        CHAR_BRUSHING_TIME,
        CHAR_BRUSHING_STATE,
        CHAR_BRUSHING_MODE,
        CHAR_INTENSITY,
        CHAR_ROUTINE_LENGTH,
        CHAR_QUADPACER_SEGMENT,
        CHAR_SESSION_ID,
        CHAR_LATEST_SESSION_ID,
        CHAR_BRUSHHEAD_SERIAL,
    )

    /** Subscribed only while the stored-session transfer is running. */
    val SESSION_NOTIFY_CHARS: List<UUID> = listOf(
        CHAR_ACTIVE_SESSION_ID,
        CHAR_SESSION_DATA,
        CHAR_SESSION_ACTION,
    )

    val SONICARE_SERVICE_UUIDS: List<UUID> = listOf(
        SVC_SONICARE, SVC_ROUTINE, SVC_STORAGE, SVC_SENSOR, SVC_BRUSHHEAD,
    )
}
