package com.shrenixcodes.paisatrail

private val amountInText = Regex("""(?:₹|\bRs\.?|\bINR)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)

// Words that mark an amount as a balance or limit rather than the payment itself.
private val notPayment = Regex("""(bal|balance|limit)[^\d₹]{0,12}$""", RegexOption.IGNORE_CASE)

/** First rupee amount in shared text such as a bank SMS: "Rs.250.00 debited..." -> 25000. */
fun findAmount(text: String): Long? = amountInText.findAll(text)
    .filterNot { notPayment.containsMatchIn(text.substring(maxOf(0, it.range.first - 20), it.range.first)) }
    .firstNotNullOfOrNull { parsePaise(it.groupValues[1]) }

/** A request from outside the app to open the add sheet; [id] makes each request distinct. */
data class AddRequest(val paise: Long?, val income: Boolean = false, val id: Long = System.nanoTime())
