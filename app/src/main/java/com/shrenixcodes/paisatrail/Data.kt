package com.shrenixcodes.paisatrail

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow

/** Outlives any screen, so a save or delete started just before the app closes still finishes. */
val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

@Entity
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paise: Long,
    val category: String,
    val note: String,
    val createdAt: Long = System.currentTimeMillis(),
    // Default must match MIGRATION_1_2, or Room rejects the upgraded table.
    @ColumnInfo(defaultValue = "0") val isIncome: Boolean = false,
)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM Expense ORDER BY createdAt DESC")
    fun all(): Flow<List<Expense>>

    @Upsert suspend fun save(expense: Expense)
    @Insert suspend fun insertAll(expenses: List<Expense>)

    @Query("SELECT COALESCE(SUM(paise), 0) FROM Expense WHERE isIncome = 0 AND createdAt >= :from AND createdAt < :to")
    suspend fun spentBetween(from: Long, to: Long): Long
    @Delete suspend fun delete(expense: Expense)
}

@Database(entities = [Expense::class, Recurring::class], version = 3, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun expenses(): ExpenseDao
    abstract fun recurring(): RecurringDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "paisa.db")
                .addMigrations(*allMigrations)
                .build().also { instance = it }
        }
    }
}

/** v2 adds income. Existing rows become expenses; nothing is dropped. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Expense ADD COLUMN isIncome INTEGER NOT NULL DEFAULT 0")
    }
}

/** Every migration, oldest first. A getter so it never sees a migration before it is initialised. */
val allMigrations get() = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

/** v3 adds monthly repeats. Must match the table Room generates for [Recurring]. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `Recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `paise` INTEGER NOT NULL, " +
                "`category` TEXT NOT NULL, `note` TEXT NOT NULL, `isIncome` INTEGER NOT NULL, `dayOfMonth` INTEGER NOT NULL, " +
                "`lastMonth` INTEGER NOT NULL)",
        )
    }
}
