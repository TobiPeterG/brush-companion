package io.github.tobipeterg.brushcompanion.ble

import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.data.isDated
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Transfers the handle's stored session records over the classic protocol:
 * selects a record kind (routine, pressure summary, brush head), starts the
 * transfer, collects the notification chunks and waits for the status
 * notification on the control point. Split out of [ClassicGattProtocol] so
 * the protocol class stays about the live link and state.
 */
class StoredRecordFetcher(
    private val transport: GattTransport,
    private val timeouts: BleTimeouts,
) {
    /** Set while a transfer is running; chunks arriving outside are ignored. */
    @Volatile
    var transferActive: Boolean = false
        private set

    private var statusHolder = CompletableDeferred<Int>()
    private val chunks = CopyOnWriteArrayList<ByteArray>()
    private val header = CopyOnWriteArrayList<ByteArray>()

    data class RecordResult(val status: Int, val chunks: List<ByteArray>, val header: List<ByteArray>)

    /** Called from the notification handler for session data, header and status characteristics. */
    fun onChunk(value: ByteArray) {
        if (transferActive) chunks.add(value)
    }

    fun onHeader(value: ByteArray) {
        if (transferActive) header.add(value)
    }

    fun onStatus(value: ByteArray) {
        if (transferActive && !statusHolder.isCompleted) {
            statusHolder.complete(value.firstOrNull()?.toInt() ?: 0)
        }
    }

    /**
     * Select a record kind for a stored session, start the transfer and wait
     * for the handle's status notification. Returns null on timeout (the
     * transfer is cancelled so the handle is usable again).
     */
    suspend fun requestRecord(sessionId: Int, kind: Int): RecordResult? {
        chunks.clear()
        header.clear()
        statusHolder = CompletableDeferred()
        transferActive = true
        try {
            transport.write(Gatt.CHAR_ACTIVE_SESSION_ID, ClassicDecoder.le16(sessionId), timeouts.writeMs)
            transport.write(Gatt.CHAR_SESSION_TYPE, byteArrayOf(kind.toByte()), timeouts.writeMs)
            transport.write(
                Gatt.CHAR_SESSION_ACTION, byteArrayOf(ACTION_START.toByte()), timeouts.writeMs,
            )
            val status = try {
                withTimeout(timeouts.recordTransferMs) { statusHolder.await() }
            } catch (e: TimeoutCancellationException) {
                runCatching {
                    transport.write(
                        Gatt.CHAR_SESSION_ACTION,
                        byteArrayOf(ACTION_CANCEL.toByte()),
                        timeouts.writeMs,
                    )
                }
                return null
            }
            return RecordResult(status, chunks.toList(), header.toList())
        } finally {
            transferActive = false
            // Give late pieces a moment, then stop listening to the abandoned transfer.
            delay(50)
            chunks.clear()
        }
    }

    /**
     * Fetch the handle's own record of a stored session: routine record,
     * pressure summary (kind 5) and brush head record (kind 4).
     * Returns a [Session] or null if the handle has nothing usable.
     */
    suspend fun fetchStoredSession(sessionId: Int, model: String?): Session? {
        val routine = requestRecord(sessionId, KIND_ROUTINE) ?: return null
        val record = routine.chunks.firstOrNull() ?: return null
        val decoded = ClassicDecoder.decodeSessionRecord(record, model) ?: return null

        val pressureRes = requestRecord(sessionId, KIND_PRESSURE)
        val pressure = ClassicDecoder.decodePressureSummary(
            pressureRes?.chunks?.firstOrNull(),
            pressureRes?.header ?: emptyList(),
            sessionId,
            decoded.duration,
        )

        val headRes = requestRecord(sessionId, KIND_BRUSHHEAD)
        val head = headRes?.let { res ->
            if (res.header.isNotEmpty() && ClassicDecoder.announcedLength(res.header, sessionId) == null) null
            else ClassicDecoder.decodeBrushHeadRecord(res.chunks.firstOrNull())
        }

        // Put the routine kind back: the handle's counters describe the selected kind.
        transport.write(Gatt.CHAR_SESSION_TYPE, byteArrayOf(KIND_ROUTINE.toByte()), timeouts.writeMs)

        val startedAt = if (isDated(decoded.timestamp)) decoded.timestamp * 1000L
        else System.currentTimeMillis() - decoded.duration * 1000L

        return Session(
            key = "stored-${decoded.sessionId}",
            sessionId = decoded.sessionId,
            startedAt = startedAt,
            duration = decoded.duration,
            routineLength = decoded.routineLength,
            mode = decoded.mode,
            intensity = decoded.intensity,
            pressureSeconds = pressure,
            brushHeadSerial = head?.serial,
            brushHeadType = head?.type,
            brushHeadUsage = head?.usage,
            handledStamp = decoded.timestamp,
            source = "app",
        )
    }

    companion object {
        const val KIND_ROUTINE = 0
        const val KIND_BRUSHHEAD = 4
        const val KIND_PRESSURE = 5
        const val ACTION_START = 0
        const val ACTION_CANCEL = 2
    }
}
