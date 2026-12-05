package com.shrenixcodes.paisatrail

import androidx.room.*
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** An entry that repeats every month on [dayOfMonth]; [lastMonth] is the last month already added (see [key]). */
@Entity
data class Recurring(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paise: Long,
    val category: String,
    val note: String,
    val isIncome: Boolean,
    val dayOfMonth: Int,
    val lastMonth: Int,
)

@Dao
interface RecurringDao {
    @Query("SELECT * FROM Recurring ORDER BY dayOfMonth")
    fun all(): Flow<List<Recurring>>

    @Query("SELECT * FROM Recurring") suspend fun list(): List<Recurring>
    @Insert suspend fun add(rule: Recurring)
    @Update suspend fun update(rule: Recurring)
    @Delete suspend fun delete(rule: Recurring)
}

/** Entries [rule] owes up to and including [today], and the month to record as done. Day 31 lands on the 30th or 28th in shorter months. */
fun dueEntries(rule: Recurring, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Pair<List<Expense>, Int> {
    val due = mutableListOf<Expense>()
    var last = rule.lastMonth
    var month = monthOfKey(rule.lastMonth).plusMonths(1)
    while (true) {
        val date = month.atDay(minOf(rule.dayOfMonth, month.lengthOfMonth()))
        if (date > today) break
        due += Expense(
            paise = rule.paise, category = rule.category, note = rule.note, isIncome = rule.isIncome,
            createdAt = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
        )
        last = month.key()
        month = month.plusMonths(1)
    }
    return due to last
}

private val recurringLock = Mutex()

/** Adds every repeat that has come due. Runs when the app opens and at midnight.
 *  ponytail: nothing is added while the app stays closed; missed months are caught up on next open. */
suspend fun AppDb.addDueRecurring(today: LocalDate) = recurringLock.withLock {
    withTransaction {
        recurring().list().forEach { rule ->
            val (due, last) = dueEntries(rule, today)
            if (due.isNotEmpty()) {
                expenses().insertAll(due)
                recurring().update(rule.copy(lastMonth = last))
            }
        }
    }
}
