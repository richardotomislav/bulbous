package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.BulbGroup
import com.rtapps.bulbous.model.WizBulb

/**
 * Pure aggregation of a [BulbGroup]'s member bulbs into the single virtual [WizBulb] the UI
 * treats as one entity (state = any member on, dimming/temp/rssi = average across members,
 * color = first RGB-capable member, etc.) — extracted out of [BulbRepository]'s `bulbs` derived
 * `StateFlow` since it has no dependency on repository state beyond the two lists passed in.
 */
fun buildVirtualGroupBulb(group: BulbGroup, actualBulbs: List<WizBulb>): WizBulb {
    val members = actualBulbs.filter { it.mac in group.bulbMacs }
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
        mac = group.id,
        state = isAnyOn,
        dimming = avgDimming,
        sceneId = members.firstOrNull { it.sceneId != 0 }?.sceneId ?: 0,
        temp = avgTemp,
        r = rgbBulb?.r,
        g = rgbBulb?.g,
        b = rgbBulb?.b,
        rssi = if (members.isNotEmpty()) members.map { it.rssi }.average().toInt().coerceIn(-100, 0) else -60,
        speed = members.firstOrNull { it.speed != null }?.speed,
        alias = group.name,
        homeId = group.homeId,
        hasRgb = supportsRgb,
        hasTemp = supportsTemp,
        iconType = group.iconType,
        isOnline = isAnyOnline
    )
}
