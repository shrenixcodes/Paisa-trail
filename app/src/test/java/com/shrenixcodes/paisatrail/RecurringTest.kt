package com.shrenixcodes.paisatrail

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringTest {
    private val rent = Recurring(paise = 12_000_00, category = "Bills", note = "Rent", isIncome = false, dayOfMonth = 31, lastMonth = YearMonth.of(2026, 1).key())

    private fun days(entries: List<Expense>) =
        entries.map { java.time.Instant.ofEpochMilli(it.createdAt).atZone(ZoneOffset.UTC).toLocalDate() }

    @Test fun clampsToShortMonthsAndCatchesUp() {
        val (due, last) = dueEntries(rent, LocalDate.of(2026, 3, 31), ZoneOffset.UTC)
        assertEquals(listOf(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31)), days(due))
        assertEquals(YearMonth.of(2026, 3).key(), last)
    }

    @Test fun waitsForTheDay() {
        val (due, last) = dueEntries(rent, LocalDate.of(2026, 2, 27), ZoneOffset.UTC)
        assertEquals(emptyList<LocalDate>(), days(due))
        assertEquals(rent.lastMonth, last)
    }

    @Test fun monthKeysRoundTrip() {
        assertEquals(YearMonth.of(2026, 12), monthOfKey(YearMonth.of(2026, 12).key()))
    }
}
