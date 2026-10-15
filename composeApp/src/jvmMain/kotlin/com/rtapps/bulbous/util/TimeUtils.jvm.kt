package com.rtapps.bulbous.util

import java.time.Instant
import java.time.ZoneId

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun localZoneOffsetMillisAt(epochMillis: Long): Int =
    ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(epochMillis)).totalSeconds * 1_000



