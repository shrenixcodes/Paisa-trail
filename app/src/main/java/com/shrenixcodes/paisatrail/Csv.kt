package com.shrenixcodes.paisatrail

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

fun toCsv(expenses: List<Expense>, zone: ZoneId = ZoneId.systemDefault()): String =
    buildString {
        appendLine("date,amount_inr,category,note")
        expenses.forEach {
            val date = Instant.ofEpochMilli(it.createdAt).atZone(zone).format(stamp)
            appendLine("$date,${paiseInput(it.paise)},${cell(it.category)},${cell(it.note)}")
        }
    }

/** Quote cells with commas, quotes or newlines; neutralise leading = + - @ tab and CR so spreadsheets don't run formulas. */
private fun cell(text: String): String {
    val safe = if (text.isNotEmpty() && text[0] in "=+-@\t\r") "'$text" else text
    return if (safe.any { it in ",\"\n\r" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
}
