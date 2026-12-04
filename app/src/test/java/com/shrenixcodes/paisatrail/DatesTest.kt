package com.shrenixcodes.paisatrail

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DatesTest {
    @Test fun labelsRecentDays() {
        val today = LocalDate.of(2026, 1, 1)
        assertEquals("Today", dayLabel(today, today))
        assertEquals("Yesterday", dayLabel(LocalDate.of(2025, 12, 31), today))
    }
}
