package io.github.tobipeterg.brushcompanion.ha

import io.github.tobipeterg.brushcompanion.data.BatterySample
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.HabitEntry
import io.github.tobipeterg.brushcompanion.data.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Talks to the Brush Companion integration in Home Assistant.
 *
 * Two token types are supported:
 *  - a pairing token from the QR code the integration shows: sent as
 *    `X-Brush-Token` to the integration's own HTTP API
 *    `/api/brush_companion/...` (no HA user involved);
 *  - a Home Assistant long-lived access token (a JWT starting with "eyJ"):
 *    sent as a Bearer token to the classic `brush_companion.*` services.
 */
class HomeAssistantApi(
    private val baseUrl: String,
    private val token: String,
    private val client: OkHttpClient = sharedClient,
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val isJwt: Boolean get() = token.startsWith("eyJ")

    private fun apiUrl(endpoint: String) =
        baseUrl.trimEnd('/') + "/api/brush_companion/$endpoint"

    private fun serviceUrl(service: String) =
        baseUrl.trimEnd('/') + "/api/services/brush_companion/$service"

    private fun auth(builder: Request.Builder): Request.Builder =
        if (isJwt) builder.header("Authorization", "Bearer $token")
        else builder.header("X-Brush-Token", token)

    /**
     * Parses a response body. A service call without `?return_response`
     * answers with a JSON array of changed states (`[]` when nothing
     * changed), not an object; that array only means the call went through,
     * so it yields null. Anything that is neither an object nor an array
     * (blank, HTML from a proxy) still fails.
     */
    private fun parseObject(text: String): JSONObject? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("[")) return null
        return JSONObject(trimmed)
    }

    private fun post(path: String, body: JSONObject, query: String = ""): JSONObject? {
        val req = auth(Request.Builder().url(path + query))
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(jsonType))
            .build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HA ${resp.code}: ${text.take(300)}")
            }
            return parseObject(text)
        }
    }

    private fun get(path: String): JSONObject? {
        val req = auth(Request.Builder().url(path)).get().build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HA ${resp.code}: ${text.take(300)}")
            }
            return parseObject(text)
        }
    }

    /**
     * Checks that the URL is reachable and the token accepted. Returns the
     * brush name for a pairing token, or "ok" when there is none: a JWT only
     * proves the API answers; its greeting "API running." is not a name.
     */
    suspend fun check(): Result<String> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            if (isJwt) {
                val req = Request.Builder()
                    .url(baseUrl.trimEnd('/') + "/api/")
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    // A 2xx from /api/ is the confirmation; the body is just a greeting.
                    resp.body?.string()
                    "ok"
                }
            } else {
                val resp = get(apiUrl("check")) ?: throw IllegalStateException("empty response")
                resp.optString("name", "ok")
            }
        }
    }

    // ------------------------------------------------------------------ push

    /**
     * Pushes a list either to the classic service (JWT) or to the matching
     * HTTP API endpoint (pairing token). The service name and the endpoint
     * name are not always derivable from each other ("get_sessions" vs
     * "sessions"), so both are passed explicitly.
     */
    private suspend fun pushItems(
        service: String,
        endpoint: String,
        key: String,
        mapper: (JSONArray) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val arr = JSONArray()
            mapper(arr)
            if (arr.length() == 0) return@runCatchingCancellable
            val url = if (isJwt) serviceUrl(service) else apiUrl(endpoint)
            post(url, JSONObject().put(key, arr))
            Unit
        }
    }

    suspend fun pushSessions(sessions: List<Session>): Result<Unit> =
        pushItems("ingest_sessions", "sessions", "sessions") { arr -> sessions.forEach { arr.put(it.toHaJson()) } }

    suspend fun pushHabits(habits: List<HabitEntry>): Result<Unit> =
        pushItems("ingest_habits", "habits", "habits") { arr -> habits.forEach { arr.put(it.toJson()) } }

    suspend fun pushBrushHeads(heads: List<BrushHead>): Result<Unit> =
        pushItems("ingest_brushheads", "brushheads", "brushheads") { arr ->
            heads.forEach { h ->
                arr.put(JSONObject().apply {
                    put("serial", h.serial)
                    put("type", h.type ?: JSONObject.NULL)
                    if (h.kindFamily != null) put("kind_family", h.kindFamily)
                    if (h.usageSeconds != null) put("usage_seconds", h.usageSeconds)
                    if (h.limitSeconds != null) put("limit_seconds", h.limitSeconds)
                    put("sessions", h.sessions)
                    if (h.firstSeen > 0) put("first_seen", h.firstSeen / 1000.0)
                    put("last_seen", h.lastSeen / 1000.0)
                })
            }
        }

    /** Pushes one battery observation; the integration keeps the newest one. */
    suspend fun pushBattery(sample: BatterySample): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val body = JSONObject().put("battery", JSONObject().apply {
                put("at", java.time.Instant.ofEpochMilli(sample.at).toString())
                put("level", sample.level)
                put("charging", sample.charging)
            })
            val url = if (isJwt) serviceUrl("ingest_battery") else apiUrl("battery")
            post(url, body)
            Unit
        }
    }

    // ------------------------------------------------------------------ pull

    private suspend fun <T> fetchList(
        service: String,
        endpoint: String,
        key: String,
        parse: (JSONObject) -> T?,
    ): Result<List<T>> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val wrapper = if (isJwt) {
                post(serviceUrl(service), JSONObject(), "?return_response")
                    ?.optJSONObject("service_response")
            } else {
                get(apiUrl(endpoint))
            } ?: return@runCatchingCancellable emptyList()
            val arr = wrapper.optJSONArray(key) ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                runCatchingCancellable { parse(arr.getJSONObject(i)) }.getOrNull()
            }
        }
    }

    suspend fun fetchSessions(): Result<List<Session>> =
        fetchList("get_sessions", "sessions", "sessions") { Session.fromHaJson(it) }

    suspend fun fetchHabits(): Result<List<HabitEntry>> =
        fetchList("get_habits", "habits", "habits") { HabitEntry.fromJson(it) }

    companion object {
        /** One shared HTTP client: one connection pool and thread pool per process. */
        val sharedClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
        }
    }
}
