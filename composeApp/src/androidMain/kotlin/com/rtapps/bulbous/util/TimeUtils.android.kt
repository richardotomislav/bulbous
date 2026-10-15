package com.rtapps.bulbous.util

import java.time.Instant
import java.time.ZoneId

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun localZoneOffsetMillisAt(epochMillis: Long): Int =
    ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(epochMillis)).totalSeconds * 1_000




actual fun localStampOf(epochMillis: Long): LocalStamp {
    val local = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    return LocalStamp(local.dayOfWeek.value, local.hour, local.minute)
}
