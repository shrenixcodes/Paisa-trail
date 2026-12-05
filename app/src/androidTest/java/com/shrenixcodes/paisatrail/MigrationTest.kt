package com.shrenixcodes.paisatrail

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @Test fun upgradeFromV1KeepsExpenses() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test.db"
        ctx.deleteDatabase(name)
        // The exact table version 0.1 of the app created.
        ctx.openOrCreateDatabase(name, 0, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `Expense` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`paise` INTEGER NOT NULL, `category` TEXT NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
            )
            db.execSQL("INSERT INTO Expense (paise, category, note, createdAt) VALUES (25000, 'Food', 'old chai', 1700000000000)")
            db.version = 1
        }
        val room = Room.databaseBuilder(ctx, AppDb::class.java, name).addMigrations(*allMigrations).build()
        try {
            assertEquals(listOf(Expense(1, 25000, "Food", "old chai", 1700000000000, false)), room.expenses().all().first())
        } finally {
            room.close()
            ctx.deleteDatabase(name)
        }
    }
}
