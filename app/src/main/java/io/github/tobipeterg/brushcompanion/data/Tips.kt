package io.github.tobipeterg.brushcompanion.data

import androidx.annotation.StringRes
import io.github.tobipeterg.brushcompanion.R

/**
 * A single tip, with localized text kept in string resources and the page it
 * is taken from. The linked page states the fact; the tips screen and the
 * tip-of-the-day card open it externally.
 */
data class Tip(
    val id: String,
    @StringRes val title: Int,
    @StringRes val body: Int,
    val sourceUrl: String,
    /** Domain shown next to the link, e.g. "nhs.uk". */
    val sourceHost: String = hostOf(sourceUrl),
)

/** A localized mode/intensity description plus the page it was taken from. */
data class Description(
    @StringRes val textRes: Int,
    val sourceUrl: String,
    val sourceHost: String = hostOf(sourceUrl),
)

fun hostOf(url: String): String = url.substringAfter("://").substringBefore('/').removePrefix("www.")

/**
 * Knowledge base about a toothbrush family: display name, which modes and
 * intensities the family has and its own device tips. New models are added
 * here; the tips screen, the tip-of-the-day card and the device card only
 * need the model string.
 *
 * The description of a mode (what it does, how long it takes) is the same
 * across families and therefore lives once in [ModeDescriptions] keyed by
 * the mode key; a family only lists which keys it supports.
 */
data class DeviceFamily(
    val id: String,
    @StringRes val nameRes: Int,
    /** mode keys (as produced by the decoder) this family has. */
    val modes: List<String>,
    /** intensity keys this family has. */
    val intensities: List<String>,
    val deviceTips: List<Tip>,
)

/** Descriptions of the brushing modes and intensities, shared by all families. */
object ModeDescriptions {
    val modes: Map<String, Description> = mapOf(
        "clean" to Description(R.string.mode_desc_clean, Sources.PHILIPS_MODES),
        "white_plus" to Description(R.string.mode_desc_white_plus, Sources.PHILIPS_MODES),
        "gum_health" to Description(R.string.mode_desc_gum_health, Sources.PHILIPS_MODES),
        "deep_clean_plus" to Description(R.string.mode_desc_deep_clean_plus, Sources.PHILIPS_MODES),
        "sensitive" to Description(R.string.mode_desc_sensitive, Sources.PHILIPS_MODES),
        "tongue_care" to Description(R.string.mode_desc_tongue_care, Sources.PHILIPS_MODES),
    )

    val intensities: Map<String, Description> = mapOf(
        "low" to Description(R.string.intensity_desc_low, Sources.PHILIPS_INTENSITY),
        "medium" to Description(R.string.intensity_desc_medium, Sources.PHILIPS_INTENSITY),
        "high" to Description(R.string.intensity_desc_high, Sources.PHILIPS_INTENSITY),
    )
}

/**
 * Source pages. Every URL here was fetched and checked to contain the claims
 * made in the tip or description that cites it.
 */
object Sources {
    /** NHS: 2 min twice a day, 1,350 ppm fluoride, don't rinse, flossing. */
    const val NHS_CLEAN = "https://www.nhs.uk/live-well/healthy-teeth-and-gums/how-to-keep-your-teeth-clean/"
    /** NHS: check-up interval 3 months to 2 years. */
    const val NHS_CHECKUPS = "https://www.nhs.uk/live-well/healthy-teeth-and-gums/dental-check-ups/"
    /** ADA: soft brush, gentle pressure, 45 degree gumline, replace 3-4 months, upright and air dry. */
    const val ADA_TOOTHBRUSHES = "https://www.ada.org/resources/ada-library/oral-health-topics/toothbrushes"
    /** ADA MouthHealthy: 45 degree angle, brush twice a day, clean between teeth once a day. */
    const val ADA_BRUSHING = "https://www.mouthhealthy.org/all-topics-a-z/brushing-your-teeth"
    /** ADA MouthHealthy: no evidence that tongue cleaning prevents bad breath. */
    const val ADA_TONGUE = "https://www.mouthhealthy.org/all-topics-a-z/tongue-scrapers"
    /** ADA MouthHealthy: wait an hour after acidic food, rinse with water afterwards. */
    const val ADA_ACIDS = "https://www.mouthhealthy.org/all-topics-a-z/dietary-acids-and-your-teeth"
    /** Philips support: table of brushing modes, durations and benefits. */
    const val PHILIPS_MODES = "https://www.philips.co.uk/c-f/XC000005380/what-are-the-brushing-modes-for-my-sonicare-toothbrush"
    /** Philips support: three intensity levels and how to change them. */
    const val PHILIPS_INTENSITY = "https://www.philips.co.uk/c-f/XC000019727/how-do-i-change-the-intensity-settings-on-my-sonicare-toothbrush"
    /** DiamondClean 9000 manual: modes, intensities, BrushSync, BrushPacer, pressure sensor. */
    const val PHILIPS_DC9000_MANUAL = "https://www.documents.philips.com/assets/20240308/574a8d8df525405a8b0eb12d01777722.pdf"
    /** Philips: Sonicare for Kids page, light and sound timer, 30 s zones, 2 min. */
    const val PHILIPS_KIDS = "https://www.philips.co.uk/c-m-pe/electric-toothbrushes/sonicare-for-kids"
    /** ProtectiveClean 4500/5100 manual: mode button below on/off, 2 or 3 modes, QuadPacer 30 s beep, 2 min auto-off. */
    const val PHILIPS_PROTECTIVECLEAN_MANUAL = "https://www.documents.philips.com/assets/20201028/7e3ecbc5c3654ec7929bac6200d0d207.pdf"
}

object DeviceFamilies {

    private val ALL_INTENSITIES = listOf("low", "medium", "high")

    private val DIAMONDCLEAN_9000 = DeviceFamily(
        id = "diamondclean_9000",
        nameRes = R.string.device_family_diamondclean9000,
        modes = listOf("clean", "white_plus", "gum_health", "deep_clean_plus"),
        intensities = ALL_INTENSITIES,
        deviceTips = listOf(
            Tip("dc9000_modes", R.string.tip_dc_modes_title, R.string.tip_dc_modes_body, Sources.PHILIPS_DC9000_MANUAL),
            Tip("dc9000_intensity", R.string.tip_dc_intensity_title, R.string.tip_dc_intensity_body, Sources.PHILIPS_DC9000_MANUAL),
            Tip("dc9000_brushsync", R.string.tip_dc_brushsync_title, R.string.tip_dc_brushsync_body, Sources.PHILIPS_DC9000_MANUAL),
            Tip("dc9000_brushpacer", R.string.tip_dc_brushpacer_title, R.string.tip_dc_brushpacer_body, Sources.PHILIPS_DC9000_MANUAL),
            Tip("dc9000_easystart", R.string.tip_dc_easystart_title, R.string.tip_dc_easystart_body, Sources.PHILIPS_DC9000_MANUAL),
        ),
    )

    private val KIDS = DeviceFamily(
        id = "kids",
        nameRes = R.string.device_family_kids,
        modes = listOf("clean"),
        intensities = ALL_INTENSITIES,
        deviceTips = listOf(
            Tip("kids_timer", R.string.tip_kids_title, R.string.tip_kids_body, Sources.PHILIPS_KIDS),
        ),
    )

    private val GENERIC = DeviceFamily(
        id = "generic",
        nameRes = R.string.device_family_generic,
        modes = listOf("clean", "white_plus", "gum_health", "deep_clean_plus", "sensitive", "tongue_care"),
        intensities = ALL_INTENSITIES,
        deviceTips = listOf(
            Tip("gen_modes", R.string.tip_gen_modes_title, R.string.tip_gen_modes_body, Sources.PHILIPS_PROTECTIVECLEAN_MANUAL),
            Tip("gen_quadpacer", R.string.tip_gen_quadpacer_title, R.string.tip_gen_quadpacer_body, Sources.PHILIPS_PROTECTIVECLEAN_MANUAL),
        ),
    )

    /** All known families, for tests and lookups. */
    val all: List<DeviceFamily> = listOf(DIAMONDCLEAN_9000, KIDS, GENERIC)

    /** Picks the family for a model string like "HX991X" or "HX991W". */
    fun forModel(model: String?): DeviceFamily {
        val m = (model ?: "").uppercase()
        return when {
            m.startsWith("HX99") -> DIAMONDCLEAN_9000
            m.startsWith("HX63") -> KIDS
            else -> GENERIC
        }
    }

    /** General oral-health tips plus the tips of the given family. */
    fun allTips(family: DeviceFamily): List<Tip> = GENERAL_TIPS + family.deviceTips

    val GENERAL_TIPS: List<Tip> = listOf(
        Tip("two_minutes", R.string.tip_two_minutes_title, R.string.tip_two_minutes_body, Sources.NHS_CLEAN),
        Tip("twice_a_day", R.string.tip_twice_a_day_title, R.string.tip_twice_a_day_body, Sources.NHS_CLEAN),
        Tip("fluoride", R.string.tip_fluoride_title, R.string.tip_fluoride_body, Sources.NHS_CLEAN),
        Tip("don_t_rinse", R.string.tip_no_rinse_title, R.string.tip_no_rinse_body, Sources.NHS_CLEAN),
        Tip("gum_line", R.string.tip_gum_line_title, R.string.tip_gum_line_body, Sources.ADA_TOOTHBRUSHES),
        Tip("soft_pressure", R.string.tip_pressure_title, R.string.tip_pressure_body, Sources.ADA_TOOTHBRUSHES),
        Tip("interdental", R.string.tip_interdental_title, R.string.tip_interdental_body, Sources.ADA_BRUSHING),
        Tip("replace_head", R.string.tip_replace_head_title, R.string.tip_replace_head_body, Sources.ADA_TOOTHBRUSHES),
        Tip("wait_after_eating", R.string.tip_wait_title, R.string.tip_wait_body, Sources.ADA_ACIDS),
        Tip("tongue", R.string.tip_tongue_title, R.string.tip_tongue_body, Sources.ADA_TONGUE),
        Tip("dentist_check", R.string.tip_dentist_title, R.string.tip_dentist_body, Sources.NHS_CHECKUPS),
        Tip("dry_storage", R.string.tip_storage_title, R.string.tip_storage_body, Sources.ADA_TOOTHBRUSHES),
    )
}

/**
 * Deterministic "tip of the day": the same tip for the whole local day on all
 * screens, different every day, independent of the number of tips.
 */
fun tipOfTheDay(tips: List<Tip>, day: java.time.LocalDate): Tip? {
    if (tips.isEmpty()) return null
    val index = Math.floorMod(day.toEpochDay() + day.dayOfYear * 7L, tips.size.toLong()).toInt()
    return tips[index]
}
