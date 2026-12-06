package com.shrenixcodes.paisatrail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun parsesRupees() {
        assertEquals(12050L, parsePaise(" 120.5 "))
        assertEquals(100L, parsePaise("1"))
        assertEquals(50L, parsePaise(".5"))
        assertEquals(120000_00L, parsePaise("1,20,000"))
        assertEquals(1234567_50L, parsePaise("₹ 1,234,567.50"))
        listOf("", ".", ".0", "0", "-5", "1.234", "abc", "1e5", "12,5", "1,,000", "1234567890")
            .forEach { assertNull(it, parsePaise(it)) }
    }

    @Test fun roundTripsEditText() {
        listOf(5L, 100_00L, 120_50L, 1234567_89L).forEach { assertEquals(it, parsePaise(paiseInput(it))) }
        assertEquals("100", paiseInput(100_00))
    }

    @Test fun comparesMonths() {
        assertEquals("↑ 50%", changeLabel(150, 100))
        assertEquals("↓ 25%", changeLabel(75, 100))
        assertEquals("Same", changeLabel(100, 100))
        assertNull(changeLabel(100, 0))
    }

    @Test fun projectsMonthEnd() {
        assertEquals(3000L, projectMonth(1000, 10, 30))
        assertNull(projectMonth(1000, 2, 30))
        assertNull(projectMonth(0, 15, 30))
    }

    @Test fun formatsIndianGrouping() {
        assertEquals("₹0.05", formatPaise(5))
        assertEquals("₹999.00", formatPaise(999_00))
        assertEquals("₹1,000.00", formatPaise(1000_00))
        assertEquals("₹1,23,45,678.90", formatPaise(12345678_90))
    }

    @Test fun typesOnKeypad() {
        fun type(keys: String) = keys.fold("") { acc, k -> typeKey(acc, k) }
        assertEquals("1250.5", type("1250.5"))
        assertEquals("0.5", type(".5"))
        assertEquals("7", type("07"))
        assertEquals("12.34", type("12.345"))
        assertEquals("1.23", type("1..2.3"))
        assertEquals("123456789", type("1234567890"))
        assertEquals("12", type("123\b"))
        assertEquals("", type("\b"))
        assertEquals(125050L, parsePaise(type("1250.5")))
    }

    @Test fun showsTypedAmountGrouped() {
        assertEquals("1,250.5", displayInput("1250.5"))
        assertEquals("12,34,567", displayInput("1234567"))
        assertEquals("0.", displayInput("0."))
    }
}
