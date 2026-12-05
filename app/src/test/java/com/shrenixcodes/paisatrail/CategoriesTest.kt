package com.shrenixcodes.paisatrail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoriesTest {
    @Test fun validatesNames() {
        assertEquals("Enter a name", categoryNameError("  ", emptyList()))
        assertEquals("Already exists", categoryNameError("food ", listOf("Food")))
        assertNull(categoryNameError("Gym", listOf("Food")))
    }
}
