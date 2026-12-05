package com.shrenixcodes.paisatrail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareTest {
    @Test fun tellsIncomeFromPayments() {
        assert(looksLikeIncome("Rs 500.00 credited to your A/c XX1234 by VPA friend@upi"))
        assert(looksLikeIncome("You have received INR 1,200 from Ravi"))
        assert(!looksLikeIncome("Rs.250 debited from A/c XX1234 and credited to shop@upi"))
        assert(!looksLikeIncome("Paid ₹99 to Chai Point"))
    }

    @Test fun spotsTransactionsNotPromosOrOtps() {
        assert(looksLikeTransaction("Rs.250.00 debited from A/c XX1234 to VPA shop@upi"))
        assert(looksLikeTransaction("You have received INR 1,200 from Ravi"))
        assert(!looksLikeTransaction("Get ₹100 cashback on your next recharge!"))
        assert(!looksLikeTransaction("OTP 482913 for payment of Rs 500. Amount will be debited. Do not share."))
    }

    @Test fun findsRupeeAmounts() {
        assertEquals(250_00L, findAmount("Rs.250.00 debited from A/c XX1234 to VPA shop@upi"))
        assertEquals(1200_50L, findAmount("INR 1,200.50 spent on your card"))
        assertEquals(99_00L, findAmount("Paid ₹99 to Chai Point"))
        assertEquals(40_00L, findAmount("rs 0 fee. Rs 40 paid"))
        assertEquals(250_00L, findAmount("Avl Bal Rs 10,000.00. Rs 250 debited via UPI"))
        assertEquals(500_00L, findAmount("Available balance is INR 9,500. Spent INR 500"))
        assertNull(findAmount("Avl Bal: Rs 12,345.00"))
        assertNull(findAmount("Your OTP is 123456"))
        assertNull(findAmount("Tours 50 left"))
    }
}
