package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.data.DeviceFamilies
import io.github.tobipeterg.brushcompanion.data.ModeDescriptions
import io.github.tobipeterg.brushcompanion.data.hostOf
import io.github.tobipeterg.brushcompanion.data.tipOfTheDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TipsTest {

    private val tips = DeviceFamilies.allTips(DeviceFamilies.forModel("HX991X"))

    @Test
    fun tipOfDayIsStableForTheSameDay() {
        val day = LocalDate.of(2026, 3, 29)
        assertEquals(tipOfTheDay(tips, day), tipOfTheDay(tips, day))
    }

    @Test
    fun tipChangesFromDayToDay() {
        val a = tipOfTheDay(tips, LocalDate.of(2026, 3, 29))
        val b = tipOfTheDay(tips, LocalDate.of(2026, 3, 30))
        assertNotEquals(a, b)
    }

    @Test
    fun tipIsAlwaysWithinTheList() {
        var day = LocalDate.of(2026, 1, 1)
        repeat(400) {
            assertTrue(tipOfTheDay(tips, day) in tips)
            day = day.plusDays(1)
        }
    }

    @Test
    fun emptyListHasNoTip() {
        assertEquals(null, tipOfTheDay(emptyList(), LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun everyTipLinksToItsSourcePage() {
        val all = DeviceFamilies.allTips(DeviceFamilies.forModel("HX991W"))
        assertTrue(all.size >= 12)
        all.forEach { tip ->
            assertTrue(tip.id, tip.sourceUrl.startsWith("https://"))
            assertTrue(tip.id, tip.sourceHost.isNotBlank())
            assertTrue(tip.id, tip.sourceHost in tip.sourceUrl)
        }
        assertEquals(all.size, all.map { it.id }.toSet().size)
    }

    @Test
    fun everyModeAndIntensityHasASource() {
        ModeDescriptions.modes.values.forEach { assertTrue(it.sourceUrl.startsWith("https://")) }
        ModeDescriptions.intensities.values.forEach { assertTrue(it.sourceUrl.startsWith("https://")) }
        for (family in DeviceFamilies.all) {
            family.deviceTips.forEach { assertTrue(it.sourceUrl.startsWith("https://")) }
        }
    }

    @Test
    fun hostIsStrippedOfSchemeAndWww() {
        assertEquals("nhs.uk", hostOf("https://www.nhs.uk/live-well/x/"))
        assertEquals("documents.philips.com", hostOf("https://www.documents.philips.com/assets/a.pdf"))
    }

    @Test
    fun modelPicksMatchingProfile() {
        val dc9000 = DeviceFamilies.forModel("HX991W")
        val kids = DeviceFamilies.forModel("HX6340")
        val generic = DeviceFamilies.forModel(null)
        assertSame(dc9000, DeviceFamilies.forModel("HX99xx"))
        assertSame(kids, DeviceFamilies.forModel("hx6390"))
        assertSame(generic, DeviceFamilies.forModel("HX6240"))
        // distinct profiles, not accidentally the same instance
        assertNotEquals(dc9000, kids)
        assertNotEquals(kids, generic)
    }
}
