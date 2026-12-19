package com.jamor.gymtracker.domain

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

@Suppress("DEPRECATION")
fun formatClock(instant: Instant, zone: TimeZone): String {
    val local = instant.toLocalDateTime(zone)
    return "%04d-%02d-%02d %02d:%02d".format(
        local.year,
        local.monthNumber,
        local.dayOfMonth,
        local.hour,
        local.minute,
    )
}

fun formatDuration(start: Instant, end: Instant): String {
    val seconds = ((end.toEpochMilliseconds() - start.toEpochMilliseconds()) / 1000).coerceAtLeast(0)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
