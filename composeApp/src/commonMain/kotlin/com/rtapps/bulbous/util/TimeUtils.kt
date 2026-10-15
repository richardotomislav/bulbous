package com.rtapps.bulbous.util

import com.rtapps.bulbous.model.LocalZone

expect fun currentTimeMillis(): Long

/**
 * The UTC offset in milliseconds in force at [epochMillis], from the platform's own zone rules —
 * the wall clock an app-side Schedule's hour/minute mean (see `evaluateSchedules`). The rules are
 * the OS's tzdata, not a copy bundled with the app, so a zone change or a DST shift is picked up
 * as soon as the device knows about it.
 */
expect fun localZoneOffsetMillisAt(epochMillis: Long): Int

/** The device's own zone as the scheduling seam reads it: the clock an evaluation needs. */
val deviceLocalZone: LocalZone = LocalZone { instant -> localZoneOffsetMillisAt(instant) }
