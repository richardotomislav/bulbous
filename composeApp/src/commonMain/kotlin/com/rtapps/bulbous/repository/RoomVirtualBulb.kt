package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.aggregatedTempRange
import com.rtapps.bulbous.model.unanimousRhythmPresetId

/**
 * Pure aggregation of a [Room]'s member bulbs into the single virtual [WizBulb] the UI
 * treats as one entity (state = any member on, dimming/temp/rssi = average across members,
 * color = first RGB-capable member, etc.) — extracted out of [BulbRepository]'s `bulbs` derived
 * `StateFlow` since it has no dependency on repository state beyond the two lists passed in.
 *
 * Hidden members are excluded, like in the Room command fan-out: a hidden bulb must not leak its
 * state into a Room card (story 13, "never appear in any surface").
 */
fun buildVirtualRoomBulb(room: Room, actualBulbs: List<WizBulb>): WizBulb {
    val members = actualBulbs.filter { it.mac in room.bulbMacs && !it.isHidden }
    val isAnyOnline = members.any { it.isOnline }
    val isAnyOn = members.any { it.state }

    val avgDimming = if (members.isNotEmpty()) {
        members.map { it.dimming }.average().toInt()
    } else {
        100
    }

    val temps = members.mapNotNull { it.temp }
    val avgTemp = if (temps.isNotEmpty()) {
        temps.average().toInt()
    } else {
        null
    }

    val rgbBulb = members.firstOrNull { it.supportsRgb }

    val supportsRgb = members.any { it.supportsRgb }
    val supportsTemp = members.any { it.supportsTemp }

    return WizBulb(
        ip = "",
        mac = room.id,
        state = isAnyOn,
        dimming = avgDimming,
        sceneId = members.firstOrNull { it.sceneId != 0 }?.sceneId ?: 0,
        temp = avgTemp,
        r = rgbBulb?.r,
        g = rgbBulb?.g,
        b = rgbBulb?.b,
        rssi = if (members.isNotEmpty()) members.map { it.rssi }.average().toInt().coerceIn(-100, 0) else -60,
        speed = members.firstOrNull { it.speed != null }?.speed,
        // Only when every member reports the same one: otherwise the Rhythm chip would promise a
        // one-tap rhythm for a Room where it would only take on some of the bulbs.
        schdPsetId = members.unanimousRhythmPresetId(),
        alias = room.name,
        homeId = room.homeId,
        hasRgb = supportsRgb,
        hasTemp = supportsTemp,
        cctRange = members.aggregatedTempRange(),
        iconType = room.iconType,
        isOnline = isAnyOnline
    )
}
