package com.shrenixcodes.paisatrail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun parsesRupees() {
        assertEquals(12050L, parsePaise(" 120.5 "))
        assertEquals(100L, parsePaise("1"))
        listOf("", "0", "-5", "1.234", "abc", "1e5").forEach { assertNull(it, parsePaise(it)) }
    }
}
