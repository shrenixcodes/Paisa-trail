package com.shrenixcodes.paisatrail

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test fun comparesVersions() {
        assertTrue(isNewer("v0.4.0", "0.3.0"))
        assertTrue(isNewer("0.10.0", "0.9.9"))
        assertTrue(isNewer("1.0", "0.9.9"))
        assertFalse(isNewer("v0.3.0", "0.3.0"))
        assertFalse(isNewer("0.3", "0.3.0"))
        assertFalse(isNewer("0.2.9", "0.3.0"))
    }
}
