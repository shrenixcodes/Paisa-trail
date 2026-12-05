package com.shrenixcodes.paisatrail

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.time.Instant
import java.time.LocalDate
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
