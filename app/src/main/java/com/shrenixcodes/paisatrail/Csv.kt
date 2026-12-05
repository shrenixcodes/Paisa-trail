package com.shrenixcodes.paisatrail

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

fun toCsv(expenses: List<Expense>, zone: ZoneId = ZoneId.systemDefault()): String =
    buildString {
        appendLine("date,type,amount_inr,category,note")
        expenses.forEach {
            val date = Instant.ofEpochMilli(it.createdAt).atZone(zone).format(stamp)
            appendLine("$date,${if (it.isIncome) "income" else "expense"},${paiseInput(it.paise)},${cell(it.category)},${cell(it.note)}")
        }
    }

/** Quote cells with commas, quotes or newlines; neutralise leading = + - @ tab and CR so spreadsheets don't run formulas. */
private fun cell(text: String): String {
    val safe = if (text.isNotEmpty() && text[0] in "=+-@\t\r") "'$text" else text
    return if (safe.any { it in ",\"\n\r" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
}

/** Shares the history as a real .csv attachment, so chat and mail apps receive a file, not a wall of text. */
fun shareCsv(context: Context, expenses: List<Expense>) {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() } // keep only the latest export around
    // ponytail: written on the main thread; fine for thousands of rows, move to IO if it ever stutters.
    val file = File(dir, "paisa-trail-${LocalDate.now()}.csv").apply { writeText(toCsv(expenses)) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, "Paisa Trail expenses")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, "Export expenses"))
}

class CsvImport(val expenses: List<Expense>, val unreadable: Int)

/** Reads a file written by [toCsv], with or without the type column. Rows it can't read are counted, not fatal. */
fun parseCsv(text: String, zone: ZoneId = ZoneId.systemDefault()): CsvImport {
    val rows = records(text.removePrefix("\uFEFF")).filter { row -> row.any { it.isNotBlank() } }
    val header = rows.firstOrNull()?.map { it.trim().lowercase() }.orEmpty()
    val col = listOf("date", "amount_inr", "category", "note").associateWith { header.indexOf(it) }
    require(col.values.none { it < 0 }) { "That file isn't a Paisa Trail export" }
    val type = header.indexOf("type")
    var unreadable = 0
    val expenses = rows.drop(1).mapNotNull { row ->
        runCatching {
            Expense(
                paise = parsePaise(row[col.getValue("amount_inr")])!!,
                category = row[col.getValue("category")].trim().ifEmpty { null }!!,
                note = unguard(row[col.getValue("note")]),
                createdAt = LocalDateTime.parse(row[col.getValue("date")].trim(), stamp).atZone(zone).toInstant().toEpochMilli(),
                isIncome = type >= 0 && row.getOrNull(type)?.trim() == "income",
            )
        }.getOrNull() ?: run { unreadable++; null }
    }
    return CsvImport(expenses, unreadable)
}

/** Identity used to skip rows that are already in the app; exports keep minutes, so compare at that precision. */
fun Expense.importKey() = listOf(createdAt / 60_000, paise, category, note, isIncome)

/** Undo [cell]'s formula guard. */
private fun unguard(text: String) =
    if (text.length > 1 && text[0] == '\'' && text[1] in "=+-@\t\r") text.drop(1) else text

/** Minimal RFC 4180 reader: quoted cells, doubled quotes, commas and newlines inside quotes. */
private fun records(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (quoted) {
            if (c != '"') cell.append(c)
            else if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ }
            else quoted = false
        } else when (c) {
            '"' -> quoted = true
            ',' -> { row.add(cell.toString()); cell.clear() }
            '\n' -> { row.add(cell.toString()); cell.clear(); rows.add(row); row = mutableListOf() }
            '\r' -> Unit
            else -> cell.append(c)
        }
        i++
    }
    if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
    return rows
}
