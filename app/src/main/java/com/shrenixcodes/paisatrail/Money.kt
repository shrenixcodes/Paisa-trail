package com.shrenixcodes.paisatrail

/** Rupee text to paise. Null unless it is a positive amount with at most 2 decimals. */
fun parsePaise(text: String): Long? {
    val clean = text.trim()
    if (!Regex("""\d{1,9}(\.\d{1,2})?""").matches(clean)) return null
    return clean.toBigDecimal().movePointRight(2).toLong().takeIf { it > 0 }
}

fun formatPaise(paise: Long): String = "₹%d.%02d".format(paise / 100, paise % 100)
