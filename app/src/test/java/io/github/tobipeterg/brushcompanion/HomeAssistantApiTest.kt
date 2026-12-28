package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.BatterySample
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.HabitEntry
import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.ha.HomeAssistantApi
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies which URL and which auth header [HomeAssistantApi] uses for the
 * two token types. A recording interceptor answers every request, so the test
 * needs no server and runs on the plain JVM.
 */
class HomeAssistantApiTest {

    private data class Recorded(val method: String, val url: String, val auth: String?, val token: String?)

    private val recorded = mutableListOf<Recorded>()
    private var responseBody = "{}"
    private var lastBody: String = ""

    private fun recordedRequestBody(): org.json.JSONObject = org.json.JSONObject(lastBody)

    private val client = OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
        val r: Request = chain.request()
        recorded += Recorded(
            method = r.method,
            url = r.url.toString(),
            auth = r.header("Authorization"),
            token = r.header("X-Brush-Token"),
        )
        lastBody = r.body?.let { b ->
            val buf = okio.Buffer()
            b.writeTo(buf)
            buf.readUtf8()
        } ?: ""
        Response.Builder()
            .request(r)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(responseBody.toResponseBody("application/json".toMediaType()))
            .build()
    }).build()

    private val pairingToken = "pair-token-123"
    private val jwt = "eyJhbGciOiJIUzI1NiJ9.payload.sig"

    private fun api(token: String) = HomeAssistantApi("http://ha.local:8123", token, client)

    @Test
    fun pairingTokenPushesToHttpEndpoint() = runBlocking {
        val r = api(pairingToken).pushSessions(
            listOf(Session("k", 1, 1_700_000_000_000L, 120, 120, "clean", "high"))
        )
        assertTrue(r.isSuccess)
        assertEquals(1, recorded.size)
        assertEquals("POST", recorded[0].method)
        assertEquals("http://ha.local:8123/api/brush_companion/sessions", recorded[0].url)
        assertEquals(pairingToken, recorded[0].token)
        assertEquals(null, recorded[0].auth)
    }

    @Test
    fun pairingTokenFetchesFromHttpEndpointNotService() = runBlocking {
        responseBody = """{"sessions":[]}"""
        val r = api(pairingToken).fetchSessions()
        assertTrue(r.isSuccess)
        assertEquals("GET", recorded[0].method)
        assertEquals("http://ha.local:8123/api/brush_companion/sessions", recorded[0].url)
    }

    @Test
    fun pairingTokenFetchesHabitsFromHttpEndpoint() = runBlocking {
        responseBody = """{"habits":[]}"""
        val r = api(pairingToken).fetchHabits()
        assertTrue(r.isSuccess)
        assertEquals("http://ha.local:8123/api/brush_companion/habits", recorded[0].url)
    }

    @Test
    fun pairingTokenPushesHabitsAndBrushHeads() = runBlocking {
        api(pairingToken).pushHabits(listOf(HabitEntry("2026-03-29", "floss", true)))
        api(pairingToken).pushBrushHeads(listOf(BrushHead("AA:BB", "adaptive_clean", usageSeconds = 1000, lastSeen = 5000)))
        assertEquals("http://ha.local:8123/api/brush_companion/habits", recorded[0].url)
        assertEquals("http://ha.local:8123/api/brush_companion/brushheads", recorded[1].url)
    }

    @Test
    fun jwtUsesClassicServiceWithBearer() = runBlocking {
        val r = api(jwt).pushSessions(
            listOf(Session("k", 1, 1_700_000_000_000L, 120, 120, "clean", "high"))
        )
        assertTrue(r.isSuccess)
        assertEquals("POST", recorded[0].method)
        assertEquals("http://ha.local:8123/api/services/brush_companion/ingest_sessions", recorded[0].url)
        assertEquals("Bearer $jwt", recorded[0].auth)
    }

    @Test
    fun jwtFetchesWithReturnResponseOnService() = runBlocking {
        responseBody = """{"service_response":{"sessions":[]}}"""
        val r = api(jwt).fetchSessions()
        assertTrue(r.isSuccess)
        assertEquals("POST", recorded[0].method)
        assertTrue(recorded[0].url.startsWith("http://ha.local:8123/api/services/brush_companion/get_sessions"))
        assertTrue(recorded[0].url.contains("return_response"))
        assertEquals("Bearer $jwt", recorded[0].auth)
    }

    @Test
    fun pairingTokenPushesBatteryToOwnEndpoint() = runBlocking {
        val r = api(pairingToken).pushBattery(BatterySample(1_700_000_000_000L, 85, charging = true))
        assertTrue(r.isSuccess)
        assertEquals("POST", recorded[0].method)
        assertEquals("http://ha.local:8123/api/brush_companion/battery", recorded[0].url)
        assertEquals(pairingToken, recorded[0].token)
    }

    @Test
    fun jwtPushesBatteryToService() = runBlocking {
        val r = api(jwt).pushBattery(BatterySample(1_700_000_000_000L, 85, charging = false))
        assertTrue(r.isSuccess)
        assertEquals("http://ha.local:8123/api/services/brush_companion/ingest_battery", recorded[0].url)
        assertEquals("Bearer $jwt", recorded[0].auth)
    }

    @Test
    fun brushHeadPayloadCarriesSessionsAndFamily() = runBlocking {
        val head = BrushHead("AA:BB", "adaptive_clean", "clean", 1000, 21600, 5000, 6000, 7)
        val r = api(pairingToken).pushBrushHeads(listOf(head))
        assertTrue(r.isSuccess)
        val body = recordedRequestBody()
        val h = body.getJSONArray("brushheads").getJSONObject(0)
        assertEquals("clean", h.optString("kind_family"))
        assertEquals(7, h.optInt("sessions"))
        assertEquals(5.0, h.optDouble("first_seen"), 0.0001)
        assertEquals(6.0, h.optDouble("last_seen"), 0.0001)
    }

    @Test
    fun ignoredSessionIsMarkedInHaPayload() {
        val payload = Session("k", 1, 1_700_000_000_000L, 120, 120).copy(ignored = true).toHaJson()
        assertTrue(payload.optBoolean("ignored"))
        // Restoring sends an explicit false so HA clears the flag as well.
        val restored = Session("k", 1, 1_700_000_000_000L, 120, 120).toHaJson()
        assertTrue(restored.has("ignored"))
        assertTrue(!restored.optBoolean("ignored"))
    }

    @Test
    fun emptyPushSendsNothing() = runBlocking {
        val r = api(pairingToken).pushSessions(emptyList())
        assertTrue(r.isSuccess)
        assertTrue(recorded.isEmpty())
    }

    @Test
    fun jwtPushAcceptsTheChangedStatesArray() = runBlocking {
        // HA answers a service call without ?return_response with a JSON
        // array of changed states ([] when nothing changed), not an object.
        responseBody = "[]"
        val r = api(jwt).pushSessions(
            listOf(Session("k", 1, 1_700_000_000_000L, 120, 120, "clean", "high"))
        )
        assertTrue(r.isSuccess)
    }

    @Test
    fun jwtPushFailsOnNonJsonBody() = runBlocking {
        responseBody = "<html>login page</html>"
        val r = api(jwt).pushSessions(
            listOf(Session("k", 1, 1_700_000_000_000L, 120, 120, "clean", "high"))
        )
        assertTrue(r.isFailure)
    }

    @Test
    fun jwtCheckReturnsPlainOkNotEmptyTheGreeting() = runBlocking {        // GET /api/ answers {"message": "API running."}; that is a greeting,
        // not a brush name, so the check must not surface it as one.
        responseBody = """{"message":"API running."}"""
        val r = api(jwt).check()
        assertTrue(r.isSuccess)
        assertEquals("ok", r.getOrNull())
        assertEquals("GET", recorded[0].method)
        assertEquals("http://ha.local:8123/api/", recorded[0].url)
        assertEquals("Bearer $jwt", recorded[0].auth)
    }

    @Test
    fun jwtCheckFailsOnUnauthorized() = runBlocking {
        responseBody = """{"message":"Unauthorized"}"""
        val unauth = OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(401)
                .message("Unauthorized")
                .body("".toResponseBody("application/json".toMediaType()))
                .build()
        }).build()
        val r = HomeAssistantApi("http://ha.local:8123", jwt, unauth).check()
        assertTrue(r.isFailure)
    }

    @Test
    fun pairingCheckReturnsTheBrushName() = runBlocking {
        responseBody = """{"ok":true,"name":"Tobias' Sonicare"}"""
        val r = api(pairingToken).check()
        assertTrue(r.isSuccess)
        assertEquals("Tobias' Sonicare", r.getOrNull())
        assertEquals("http://ha.local:8123/api/brush_companion/check", recorded[0].url)
        assertEquals(pairingToken, recorded[0].token)
    }
}
