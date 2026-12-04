package com.shrenixcodes.paisatrail

private val amountPattern = Regex("""(\d{1,9}|\d{1,3}(,\d{2,3})*,\d{3})(\.\d{1,2})?|\.\d{1,2}""")

/** Rupee text ("1,250.5", "₹ 80") to paise. Null unless a positive amount with at most 2 decimals. */
fun parsePaise(text: String): Long? {
    val clean = text.trim().removePrefix("₹").trim()
    if (!amountPattern.matches(clean)) return null
    val plain = clean.replace(",", "")
    if (plain.substringBefore('.').length > 9) return null
    return plain.toBigDecimal().movePointRight(2).toLong().takeIf { it > 0 }
}

/** Paise back to editable text: 12050 -> "120.50", 10000 -> "100". */
fun paiseInput(paise: Long): String =
    if (paise % 100 == 0L) "${paise / 100}" else "${paise / 100}.${(paise % 100).toString().padStart(2, '0')}"

/** "↑ 12%" style change from [previous] to [current]; null when there is nothing to compare. */
fun changeLabel(current: Long, previous: Long): String? {
    if (previous <= 0 || current <= 0) return null
    val pct = (current - previous) * 100 / previous
    return when {
        pct > 0 -> "↑ $pct%"
        pct < 0 -> "↓ ${-pct}%"
        else -> "Same"
    }
}

/** Straight-line month-end estimate from spending so far; null for the first 3 days, when it is mostly noise. */
fun projectMonth(spent: Long, dayOfMonth: Int, daysInMonth: Int): Long? =
    if (dayOfMonth < 4 || spent <= 0) null else spent * daysInMonth / dayOfMonth

/** Indian grouping: 12345678 paise -> "₹1,23,456.78". Built by hand so digits stay ASCII in any locale. */
fun formatPaise(paise: Long): String {
    val rupees = (paise / 100).toString()
    val grouped = if (rupees.length <= 3) rupees
    else rupees.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + rupees.takeLast(3)
    return "₹$grouped.${(paise % 100).toString().padStart(2, '0')}"
}
