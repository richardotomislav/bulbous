package com.rtapps.bulbous.model

import kotlin.math.abs

/**
 * A one-tap light preset (GLOSSARY: "Modo de luz"): the protocol parameters applied to a Bulb or
 * Room. Pure data — the label lives in the UI (`light_mode_*` strings) and application goes
 * through the repository's `applyParams`, so a mode never talks to a bulb itself.
 *
 * White/functional modes are expressed as temperature + dimming (works on any TW bulb) rather than
 * firmware scene ids, except the two the app already treats as special status scenes: Night light
 * and Dim to warm.
 */
enum class LightMode(val temp: Int?, val dimming: Int, val sceneId: Int = 0) {
    WARM_WHITE(temp = 2700, dimming = 80),
    DAYLIGHT(temp = 6500, dimming = 100),
    RELAX(temp = 2400, dimming = 30),
    FOCUS(temp = 4000, dimming = 100),
    NIGHT(temp = null, dimming = 20, sceneId = WizScene.NIGHT_LIGHT_ID),
    DIM_TO_WARM(temp = null, dimming = 60, sceneId = WizScene.DIM_TO_WARM_ID);

    /** What this mode applies — always switching the light on. */
    val params: SceneParams
        get() = SceneParams(state = true, dimming = dimming, temp = temp, sceneId = sceneId)

    /** Whether [entity]'s live state is already what this mode applies (within one slider step). */
    fun matches(entity: WizBulb): Boolean {
        val sceneId = sceneId
        val temp = temp
        return when {
            sceneId != 0 -> entity.sceneId == sceneId
            temp != null -> entity.sceneId == 0 &&
                entity.temp?.let { abs(it - temp) <= TEMPERATURE_TOLERANCE } == true
            else -> false
        }
    }

    companion object {
        /** Kelvin tolerance for "this mode is showing"; the temperature slider steps by 100K. */
        private const val TEMPERATURE_TOLERANCE = 150
    }
}

/**
 * One synthetic entity describing a whole multi-selection: on if any member is on, averaged
 * brightness/temperature, first RGB-capable member's color, and the Kelvin window every member
 * shares ([sharedTempRange]). A single-member list returns that member unchanged, so the Control
 * screen uses this for every scope.
 */
fun List<WizBulb>.aggregateBulb(): WizBulb {
    if (size == 1) return first()
    val first = first()
    val temps = mapNotNull { it.temp }
    val rgbEntity = firstOrNull { it.supportsRgb }
    return first.copy(
        ip = "",
        mac = first.mac,
        state = any { it.state },
        dimming = map { it.dimming }.average().toInt(),
        temp = if (temps.isEmpty()) null else temps.average().toInt(),
        r = rgbEntity?.r,
        g = rgbEntity?.g,
        b = rgbEntity?.b,
        sceneId = firstOrNull { it.sceneId != 0 }?.sceneId ?: 0,
        // One Kelvin goes to every member at once, so the scope offers only what all of them
        // share — the union would let the pick send a value some members clamp away on write.
        // shortcut: disjoint windows fall back to the union, so such a pick can still offer a
        // Kelvin not every member reaches; the repository's per-bulb clamp bounds the write.
        // Upgrade when a pick needs per-target values (per-member sliders).
        cctRange = sharedTempRange()?.let { listOf(it.first, it.last) } ?: aggregatedTempRange(),
        hasRgb = any { it.supportsRgb },
        hasTemp = any { it.supportsTemp },
        isOnline = any { it.isOnline },
        schdPsetId = unanimousRhythmPresetId()
    )
}

/**
 * The manufacturer Rhythm preset ([WizBulb.schdPsetId]) this scope agrees on: non-null only when
 * EVERY member reports the same one, so the Control screen's Rhythm chip can only offer a tap that
 * means the same thing for all of them. A one-member scope is trivially unanimous; an empty one
 * agrees on nothing.
 */
fun List<WizBulb>.unanimousRhythmPresetId(): Int? = map { it.schdPsetId }.distinct().singleOrNull()
