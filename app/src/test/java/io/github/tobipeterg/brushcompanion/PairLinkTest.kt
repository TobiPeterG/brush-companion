package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.ha.PairLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairLinkTest {

    @Test
    fun parsesAValidPairingLink() {
        val link = PairLink.parse(
            "brush-companion://pair?v=1&url=http%3A%2F%2F192.168.1.10%3A8123&name=Bad&token=abc123"
        )
        assertEquals("http://192.168.1.10:8123", link?.url)
        assertEquals("abc123", link?.token)
        assertEquals("Bad", link?.deviceName)
    }

    @Test
    fun decodesPercentEncodedValues() {
        val link = PairLink.parse(
            "brush-companion://pair?v=1&url=https%3A%2F%2Fha.example.org&name=Brush%20One&token=a%2Bb%3Dc"
        )
        assertEquals("https://ha.example.org", link?.url)
        assertEquals("a+b=c", link?.token)
        assertEquals("Brush One", link?.deviceName)
    }

    @Test
    fun acceptsTheLinkAsFragment() {
        val link = PairLink.parse(
            "brush-companion://pair#v=1&url=http%3A%2F%2Fha.local%3A8123&token=xyz"
        )
        assertEquals("http://ha.local:8123", link?.url)
        assertEquals("xyz", link?.token)
        assertNull(link?.deviceName)
    }

    @Test
    fun rejectsForeignSchemesVersionsAndMissingParts() {
        assertNull(PairLink.parse(null))
        assertNull(PairLink.parse(">"))
        assertNull(PairLink.parse("https://example.org/pair?v=1&url=http://x&token=y"))
        assertNull(PairLink.parse("brush-companion://pair?v=2&url=http://x&token=y"))
        assertNull(PairLink.parse("brush-companion://pair?v=1&url=ftp://x&token=y"))
        assertNull(PairLink.parse("brush-companion://pair?v=1&url=http://x"))
        assertNull(PairLink.parse("brush-companion://pair?v=1&token=y"))
    }

    @Test
    fun trimsTrailingSlashFromUrl() {
        val link = PairLink.parse("brush-companion://pair?v=1&url=http%3A%2F%2Fha.local%3A8123%2F&token=t")
        assertEquals("http://ha.local:8123", link?.url)
    }
}
