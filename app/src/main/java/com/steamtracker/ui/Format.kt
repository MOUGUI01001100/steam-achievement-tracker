package com.steamtracker.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/** Formats a Steam unix timestamp (seconds) as a localized date. */
fun formatUnixDate(seconds: Long): String =
    Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()).format(dateFormat)

fun formatPlaytime(minutes: Long): String = when {
    minutes <= 0 -> "Never played"
    minutes < 60 -> "$minutes min"
    else -> "${minutes / 60} h"
}
