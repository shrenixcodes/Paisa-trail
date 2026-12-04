package com.shrenixcodes.paisatrail

import java.time.LocalDate
import java.time.format.DateTimeFormatter

fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "EEE, d MMM" else "d MMM yyyy"))
}
