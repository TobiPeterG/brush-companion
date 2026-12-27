package io.github.tobipeterg.brushcompanion.data

/**
 * Known brush head models. The wire value (the string the decoder produces
 * from the tag's type byte) is kept as [key] so it can still be stored in
 * JSON and sent to Home Assistant unchanged; [fromKey] maps it back.
 */
enum class BrushHeadType(val key: String) {
    ADAPTIVE_CLEAN("adaptive_clean"),
    ADAPTIVE_WHITE("adaptive_white"),
    ADAPTIVE_GUMS("adaptive_gums"),
    TONGUE_CLEAN("tongue_clean"),
    PREMIUM_ALL_IN_ONE("premium_all_in_one"),
    SENSITIVE("sensitive"),
    NON_RFID("non_rfid"),
    ;

    companion object {
        private val byKey = entries.associateBy { it.key }

        /** Wire code of the head's tag (0x4220 first byte) to the enum. */
        private val BY_CODE: Map<Int, BrushHeadType> = mapOf(
            0 to ADAPTIVE_CLEAN,
            1 to ADAPTIVE_WHITE,
            2 to ADAPTIVE_GUMS,
            3 to TONGUE_CLEAN,
            4 to PREMIUM_ALL_IN_ONE,
            5 to SENSITIVE,
            6 to NON_RFID,
        )

        /** Returns null for unknown type strings, so new models degrade gracefully. */
        fun fromKey(key: String?): BrushHeadType? = key?.let { byKey[it] }

        /** Key of the head type with this wire code, or null for unknown codes. */
        fun keyForCode(code: Int): String? = BY_CODE[code]?.key

        fun fromCode(code: Int): BrushHeadType? = BY_CODE[code]
    }
}

/** Parsed head type of a session, or null when unknown. */
val Session.headType: BrushHeadType?
    get() = BrushHeadType.fromKey(brushHeadType)

/** Parsed head type of a tracked brush head, or null when unknown. */
val BrushHead.headType: BrushHeadType?
    get() = BrushHeadType.fromKey(type)
