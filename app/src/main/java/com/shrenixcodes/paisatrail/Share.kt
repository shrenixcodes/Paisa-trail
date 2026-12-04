package com.shrenixcodes.paisatrail

private val amountInText = Regex("""(?:₹|\bRs\.?|\bINR)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)

/** First rupee amount in shared text such as a bank SMS: "Rs.250.00 debited..." -> 25000. */
fun findAmount(text: String): Long? = amountInText.findAll(text).firstNotNullOfOrNull { parsePaise(it.groupValues[1]) }

/** A request from outside the app to open the add sheet; [id] makes each request distinct. */
data class AddRequest(val paise: Long?, val id: Long = System.nanoTime())
