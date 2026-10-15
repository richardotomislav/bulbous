package com.rtapps.bulbous.util

import com.rtapps.bulbous.model.LocalZone
import java.time.Instant
import java.time.ZoneId

fun currentTimeMillis(): Long = System.currentTimeMillis()

/**
 * The UTC offset in milliseconds in force at [epochMillis], from the platform's own zone rules —
 * the wall clock an app-side Schedule's hour/minute mean (see `evaluateSchedules`). The rules are
 * the OS's tzdata, not a copy bundled with the app, so a zone change or a DST shift is picked up
 * as soon as the device knows about it.
 */
fun localZoneOffsetMillisAt(epochMillis: Long): Int =
    ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(epochMillis)).totalSeconds * 1_000

/** The device's own zone as the scheduling seam reads it: the clock an evaluation needs. */
val deviceLocalZone: LocalZone = LocalZone { instant -> localZoneOffsetMillisAt(instant) }

/**
 * Local wall-clock parts of an instant, as a UI has to say them: ISO-8601 weekday (Monday = 1 ...
 * Sunday = 7, the numbering [com.rtapps.bulbous.model.Schedule.days] uses), hour and minute.
 */
data class LocalStamp(val isoDayOfWeek: Int, val hour: Int, val minute: Int)

/** [epochMillis] on the device's own clock — the wall clock a Schedule's hour/minute mean. */
fun localStampOf(epochMillis: Long): LocalStamp {
    val local = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    return LocalStamp(local.dayOfWeek.value, local.hour, local.minute)
}
