package com.shrenixcodes.paisatrail

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {
    @Test fun escapesCells() {
        val csv = toCsv(
            listOf(
                Expense(1, 120_50, "Food", "tea, \"samosa\"", 0),
                Expense(2, 99_00, "Bills", "=SUM(A1)", 0),
            ),
            ZoneOffset.UTC,
        )
        assertEquals(
            "date,type,amount_inr,category,note\n" +
                "1970-01-01 00:00,expense,120.50,Food,\"tea, \"\"samosa\"\"\"\n" +
                "1970-01-01 00:00,expense,99,Bills,'=SUM(A1)\n",
            csv,
        )
        assert(toCsv(listOf(Expense(3, 100, "Food", "\t=1+1", 0)), ZoneOffset.UTC).endsWith(",'\t=1+1\n"))
    }
}
