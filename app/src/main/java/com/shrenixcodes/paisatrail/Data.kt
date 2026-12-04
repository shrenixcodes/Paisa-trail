package com.shrenixcodes.paisatrail

import android.content.Context
import androidx.room.*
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
)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM Expense ORDER BY createdAt DESC")
    fun all(): Flow<List<Expense>>

    @Upsert suspend fun save(expense: Expense)
    @Delete suspend fun delete(expense: Expense)
}

@Database(entities = [Expense::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun expenses(): ExpenseDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "paisa.db")
                .build().also { instance = it }
        }
    }
}
