package com.shrenixcodes.paisatrail

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataTest {
    private lateinit var db: AppDb

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDb::class.java).build()
    }

    @After fun close() = db.close()

    @Test fun repeatsCatchUpOnceAndWidgetTotalSkipsIncome() = runBlocking {
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        db.recurring().add(
            Recurring(paise = 100_00, category = "Bills", note = "Phone", isIncome = false, dayOfMonth = 1, lastMonth = month.minusMonths(2).key()),
        )
        db.addDueRecurring(today)
        db.addDueRecurring(today) // running again must not add duplicates
        assertEquals(2, db.expenses().all().first().size)
        assertEquals(month.key(), db.recurring().list().single().lastMonth)

        db.expenses().save(Expense(paise = 50_000_00, category = "Salary", note = "", isIncome = true))
        val zone = ZoneId.systemDefault()
        val spent = db.expenses().spentBetween(
            month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        assertEquals(100_00L, spent)
    }
}
