package com.shrenixcodes.paisatrail

import android.content.Context
import androidx.compose.runtime.mutableStateListOf

val builtInCategories = linkedMapOf(
    "Food" to "🍜", "Travel" to "🚌", "Bills" to "🧾", "Shopping" to "🛍️", "Other" to "✨",
)

/** Kinds of income; the sheet offers these instead of expense categories. */
val incomeCategories = listOf("Salary", "Refund", "Gift", "Income")

/** Expense categories the user added, as name to emoji, in the order they were added. */
val customCategories = mutableStateListOf<Pair<String, String>>()

private const val KEY = "custom_categories"

private fun prefs(context: Context) = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

fun loadCategories(context: Context) {
    if (customCategories.isNotEmpty()) return
    prefs(context).getString(KEY, "").orEmpty().lines().filter { '\t' in it }.forEach {
        val (icon, name) = it.split('\t', limit = 2)
        customCategories += name to icon
    }
}

private fun save(context: Context) {
    prefs(context).edit().putString(KEY, customCategories.joinToString("\n") { "${it.second}\t${it.first}" }).apply()
}

fun addCategory(context: Context, name: String, icon: String) {
    customCategories += name to icon
    save(context)
}

fun removeCategory(context: Context, name: String) {
    customCategories.removeAll { it.first == name }
    save(context)
}

/** Why [name] can't be a new category, or null if it can. */
fun categoryNameError(name: String, existing: Collection<String>): String? {
    val clean = name.trim()
    return when {
        clean.isEmpty() -> "Enter a name"
        existing.any { it.equals(clean, ignoreCase = true) } -> "Already exists"
        else -> null
    }
}
