package io.github.tobipeterg.brushcompanion

import io.github.tobipeterg.brushcompanion.ble.ClassicDecoder
import io.github.tobipeterg.brushcompanion.data.BrushHeadType
import io.github.tobipeterg.brushcompanion.data.DeviceFamilies
import io.github.tobipeterg.brushcompanion.data.ModeCatalog
import io.github.tobipeterg.brushcompanion.data.ModeDescriptions
import io.github.tobipeterg.brushcompanion.data.RoutinePacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keeps the key tables of the decoder, the pacing table and the label catalog in sync. */
class ModeCatalogTest {

    @Test
    fun everyDecodedModeHasALabel() {
        val modes = ClassicDecoder.ALL_MODES
        for (m in modes) {
            assertNotNull("no label for mode $m", ModeCatalog.modeNameRes(m))
            assertTrue("no pacing table for mode $m", RoutinePacing.MODE_SECTOR_SEQUENCES.containsKey(m))
        }
    }

    @Test
    fun everyDecodedIntensityHasALabel() {
        for (i in ClassicDecoder.INTENSITIES.values) {
            assertNotNull("no label for intensity $i", ModeCatalog.intensityNameRes(i))
        }
    }

    @Test
    fun unknownKeysStayRaw() {
        assertNull(ModeCatalog.modeNameRes("does_not_exist"))
        assertNull(ModeCatalog.intensityNameRes("medium_rare"))
    }

    @Test
    fun everyBrushHeadTypeHasAStableKey() {
        assertEquals(BrushHeadType.entries.size, BrushHeadType.entries.map { it.key }.toSet().size)
        assertEquals(BrushHeadType.ADAPTIVE_CLEAN, BrushHeadType.fromKey("adaptive_clean"))
        assertNull(BrushHeadType.fromKey("unknown_head"))
    }

    @Test
    fun everyDecodedModeAndIntensityHasADescription() {
        for (m in ClassicDecoder.ALL_MODES) {
            assertTrue("no description for mode $m", ModeDescriptions.modes.containsKey(m))
        }
        for (i in ClassicDecoder.INTENSITIES.values) {
            assertTrue("no description for intensity $i", ModeDescriptions.intensities.containsKey(i))
        }
    }

    @Test
    fun familiesOnlyListModesAndIntensitiesWithADescription() {
        for (family in DeviceFamilies.all) {
            assertTrue("${family.id}: unknown mode", family.modes.all { it in ClassicDecoder.ALL_MODES })
            assertTrue("${family.id}: unknown intensity", family.intensities.all { it in ClassicDecoder.INTENSITIES.values })
            assertTrue("${family.id}: mode without description", family.modes.all { ModeDescriptions.modes.containsKey(it) })
            assertTrue("${family.id}: intensity without description", family.intensities.all { ModeDescriptions.intensities.containsKey(it) })
        }
    }

    @Test
    fun pacerStepsCoversEveryModeAndFallsBackSafely() {
        assertEquals(1, RoutinePacing.pacerSteps("HX991X", "tongue_care", 20))
        assertEquals(6, RoutinePacing.pacerSteps("HX991X", "unknown_mode", 120))
        assertEquals(6, RoutinePacing.pacerSteps("HX991X", null, 120))
    }
}
