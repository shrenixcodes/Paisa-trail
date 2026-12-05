package com.shrenixcodes.paisatrail

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {
    @Test fun importRoundTrips() {
        val original = listOf(
            Expense(0, 120_50, "Food", "tea, \"samosa\"\nsecond line", 1_700_000_040_000),
            Expense(0, 99_00, "Bills", "=SUM(A1)", 1_700_000_100_000),
            Expense(0, 45_000_00, "Salary", "", 1_700_000_160_000, isIncome = true),
        )
        val back = parseCsv(toCsv(original, ZoneOffset.UTC), ZoneOffset.UTC)
        assertEquals(0, back.unreadable)
        assertEquals(original.map { it.importKey() }, back.expenses.map { it.importKey() })
    }

    @Test fun importsOldFilesAndSkipsBadRows() {
        val csv = "date,amount_inr,category,note\n2026-01-02 10:30,250,Food,chai\nnot a date,1,Food,x\n2026-01-03 09:00,-5,Food,y\n"
        val result = parseCsv(csv, ZoneOffset.UTC)
        assertEquals(1, result.expenses.size)
        assertEquals(2, result.unreadable)
        assertEquals(false, result.expenses[0].isIncome)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOtherFiles() { parseCsv("name,phone\nA,1\n") }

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
