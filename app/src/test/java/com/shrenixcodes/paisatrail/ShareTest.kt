package com.shrenixcodes.paisatrail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareTest {
    @Test fun findsRupeeAmounts() {
        assertEquals(250_00L, findAmount("Rs.250.00 debited from A/c XX1234 to VPA shop@upi"))
        assertEquals(1200_50L, findAmount("INR 1,200.50 spent on your card"))
        assertEquals(99_00L, findAmount("Paid ₹99 to Chai Point"))
        assertEquals(40_00L, findAmount("rs 0 fee. Rs 40 paid"))
        assertNull(findAmount("Your OTP is 123456"))
        assertNull(findAmount("Tours 50 left"))
    }
}
