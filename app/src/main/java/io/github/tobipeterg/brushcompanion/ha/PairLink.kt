package io.github.tobipeterg.brushcompanion.ha

import java.net.URI
import java.net.URLDecoder

/** Contents of the pairing link encoded in the Home Assistant QR code. */
data class PairLink(
    val url: String,
    val token: String,
    val deviceName: String?,
) {
    companion object {
        const val SCHEME = "brush-companion"
        const val HOST = "pair"

        /**
         * Parses `brush-companion://pair?v=1&url=...&name=...&token=...`.
         * Returns null for anything that is not a valid v1 pairing link.
         * Pure Kotlin, covered by unit tests.
         */
        fun parse(raw: String?): PairLink? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            val uri = try {
                URI(trimmed)
            } catch (e: Exception) {
                return null
            }
            if (!SCHEME.equals(uri.scheme, ignoreCase = true)) return null
            if (!HOST.equals(uri.host, ignoreCase = true)) return null
            val fragment = uri.rawFragment ?: uri.rawQuery ?: return null
            val params = fragment.split('&').mapNotNull { part ->
                val i = part.indexOf('=')
                if (i <= 0) return@mapNotNull null
                val k = decode(part.substring(0, i))
                val v = decode(part.substring(i + 1))
                k to v
            }.toMap()
            if (params["v"] != "1") return null
            val url = params["url"]?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?: return null
            val token = params["token"]?.takeIf { it.isNotBlank() } ?: return null
            val name = params["name"]?.takeIf { it.isNotBlank() }
            return PairLink(url.trimEnd('/'), token, name)
        }

        private fun decode(s: String): String = try {
            URLDecoder.decode(s, "UTF-8")
        } catch (e: Exception) {
            s
        }
    }
}
