package com.rtapps.bulbous.model

import androidx.compose.runtime.Immutable

/**
 * What a Bulb reports it can do (GLOSSARY: Capability) — color, tunable temperature and its
 * range, dimming — as reported by the bulb itself.
 *
 * Resolution is ranges-first: a reported Kelvin window or reported channels win; `moduleName`'s
 * class identifier (RGB / DDTW / TW / DW / SOCKET / FANDIM) is only a fallback hint for a
 * dimension the bulb did not report, never an override of a report.
 *
 * Unknown is optimistic by design: a bulb that reports nothing keeps every control and the
 * protocol's full Kelvin window, so a missing field can never cripple a bulb.
 */
@Immutable
data class BulbCapability(
    val hasColor: Boolean,
    val hasTemperature: Boolean,
    val tempRange: IntRange
) {
    /** [value] clamped into this bulb's own Kelvin window — every write goes through it. */
    fun clampTemp(value: Int): Int = value.coerceIn(tempRange)

    /**
     * [value] clamped into the protocol's dimming window. No bulb reports a dimming range
     * (`getUserConfig.minDimming` is a user setting, not a capability), so this is the bound
     * firmware itself enforces.
     */
    fun clampDimming(value: Int): Int = value.coerceIn(WizConstants.MIN_DIMMING, WizConstants.MAX_DIMMING)

    companion object {
        /** Nothing reported: every control, the protocol's full Kelvin window. */
        val Unknown = BulbCapability(
            hasColor = true,
            hasTemperature = true,
            tempRange = WizConstants.MIN_TEMP..WizConstants.MAX_TEMP
        )

        /**
         * Builds the capability from what the bulb reported: [reportedColor]/[reportedTemp] are
         * the `getPilot` channel/temp presence, [kelvinRange] the `cctRange` (or its older-firmware
         * `extRange`/`whiteRange` fallback). A null dimension means "not reported" and falls
         * through to [moduleName]'s hint, then to optimistic.
         */
        fun resolve(
            moduleName: String?,
            reportedColor: Boolean?,
            reportedTemp: Boolean?,
            kelvinRange: List<Int>?
        ): BulbCapability {
            val moduleClass = moduleClassOf(moduleName)
            return BulbCapability(
                hasColor = reportedColor ?: moduleClass?.hasColor ?: Unknown.hasColor,
                hasTemperature = reportedTemp ?: moduleClass?.hasTemperature ?: Unknown.hasTemperature,
                tempRange = kelvinRange
                    ?.takeIf { it.size >= 2 }
                    ?.let { it.first()..it.last() }
                    ?: Unknown.tempRange
            )
        }

        /**
         * The `moduleName` grammar `<family>_<identifier>_<revision>` (e.g. `ESP03_SHTW1C_01`):
         * the identifier's substring names the class, tested in the order upstream clients use
         * (`DDTW` before `TW`). `SOCKET`/`FANDIM` and anything else are dimmable white. Null when
         * the bulb reported no usable moduleName (fw 1.8.0 omits it) — then nothing is assumed.
         */
        private fun moduleClassOf(moduleName: String?): BulbClass? {
            val identifier = moduleName?.split("_")?.getOrNull(1)?.uppercase().orEmpty()
            return when {
                identifier.isEmpty() -> null
                "RGB" in identifier -> BulbClass.RGB
                "DDTW" in identifier -> BulbClass.TW
                "TW" in identifier -> BulbClass.TW
                else -> BulbClass.DW
            }
        }
    }
}

/** What a `moduleName` class offers; the fallback hint for a dimension the bulb did not report. */
private enum class BulbClass(val hasColor: Boolean, val hasTemperature: Boolean) {
    RGB(hasColor = true, hasTemperature = true),
    TW(hasColor = false, hasTemperature = true),
    DW(hasColor = false, hasTemperature = false)
}

/**
 * The Kelvin window of a whole scope (a Room's members, a multi-selection): the union of the ones
 * the members reported, in `cctRange` shape, or null when none reported any. The single definition
 * behind both aggregators — the Control screen bounds its ramp with it, and every member is clamped
 * to its own window again before a write goes out.
 */
fun List<WizBulb>.aggregatedTempRange(): List<Int>? {
    val reported = mapNotNull { it.cctRange }.filter { it.size >= 2 }
    return reported.takeIf { it.isNotEmpty() }?.let { ranges ->
        listOf(ranges.minOf { it.first() }, ranges.maxOf { it.last() })
    }
}

/**
 * The Kelvin window a whole pick *shares*: the intersection of its members' resolved windows, or
 * null when they do not overlap at all. A member that cannot do temperature — or reported nothing
 * — keeps [BulbCapability.Unknown]'s full window and so never narrows a pick.
 *
 * A multi-selection writes one Kelvin to every target at once, so only a window all of them can
 * reach is honest; [aggregatedTempRange]'s union would offer a value the others clamp away on
 * write, which is what the repository-side clamp exists to catch, not to paper over.
 */
fun List<WizBulb>.sharedTempRange(): IntRange? {
    if (isEmpty()) return null
    val start = maxOf { it.capability.tempRange.first }
    val end = minOf { it.capability.tempRange.last }
    return if (start <= end) start..end else null
}
