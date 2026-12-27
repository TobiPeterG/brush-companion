package io.github.tobipeterg.brushcompanion.data

/**
 * How many pacer steps (buzzes) a routine has. This is app-level knowledge
 * about the Sonicare families (six anatomical zones for adults, four for the
 * kids handle) and is kept out of the protocol decoder so the UI does not
 * depend on a specific wire protocol.
 */
object RoutinePacing {

    /**
     * Step sequences per mode (1-indexed anatomical zones). One entry per
     * pacing step, so a mode that revisits a zone has more steps than zones.
     */
    val MODE_SECTOR_SEQUENCES: Map<String, List<Int>> = mapOf(
        "clean" to listOf(1, 2, 3, 4, 5, 6),
        "white_plus" to listOf(1, 2, 3, 4, 5, 6, 2, 5),
        "gum_health" to listOf(1, 2, 3, 4, 5, 6, 1, 3, 4, 6),
        "deep_clean_plus" to listOf(1, 2, 3, 4, 5, 6),
        "sensitive" to listOf(1, 2, 3, 4, 5, 6),
        "tongue_care" to emptyList(),
    )

    /** Number of pacer steps (buzzes) of a routine. */
    fun pacerSteps(model: String?, mode: String?, routineLength: Int?): Int {
        if ((model ?: "").uppercase().startsWith("HX63")) return 4
        if (routineLength == null || routineLength <= 0) return 6
        val seq = MODE_SECTOR_SEQUENCES[mode ?: ""] ?: return 6
        return if (seq.isEmpty()) 1 else seq.size
    }
}
