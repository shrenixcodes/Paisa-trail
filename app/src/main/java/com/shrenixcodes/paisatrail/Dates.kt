package com.shrenixcodes.paisatrail

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Months as one sortable number, for storage and rememberSaveable. */
fun YearMonth.key() = year * 12 + monthValue - 1

fun monthOfKey(key: Int): YearMonth = YearMonth.of(key / 12, key % 12 + 1)

fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "EEE, d MMM" else "d MMM yyyy"))
}
