package io.github.tobipeterg.brushcompanion.ble

/**
 * What a scan looks for. Name prefixes are shared by the Sonicare classic
 * GATT handles; a future protocol with a different advertised name adds its
 * prefix here (or it is recognised by its service UUID alone).
 */
object ScanTargets {
    private val NAME_PREFIXES = listOf("Philips Sonicare", "Philips OHC")

    fun matchesName(name: String?): Boolean =
        name != null && NAME_PREFIXES.any { name.startsWith(it) }
}
