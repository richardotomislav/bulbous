package com.rtapps.bulbous.util

expect fun currentTimeMillis(): Long

/**
 * Local wall-clock parts of an instant: ISO-8601 weekday (Monday = 1 ... Sunday = 7, the
 * numbering [com.rtapps.bulbous.model.Schedule.days] uses), hour and minute.
 */
data class LocalStamp(val isoDayOfWeek: Int, val hour: Int, val minute: Int)

/**
 * The UTC offset in effect at [epochMillis], in milliseconds — the `LocalZone` the evaluator takes,
 * so a Schedule's "20:30" is the device's own 20:30 across a DST change.
 */
expect fun localZoneOffsetMillisAt(epochMillis: Long): Int

/** [epochMillis] on the device's own clock. */
expect fun localStampOf(epochMillis: Long): LocalStamp
