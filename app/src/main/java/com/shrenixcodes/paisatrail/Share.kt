package com.shrenixcodes.paisatrail

private val amountInText = Regex("""(?:₹|\bRs\.?|\bINR)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)

// Words that mark an amount as a balance or limit rather than the payment itself.
private val notPayment = Regex("""(bal|balance|limit)[^\d₹]{0,12}$""", RegexOption.IGNORE_CASE)

/** First rupee amount in shared text such as a bank SMS: "Rs.250.00 debited..." -> 25000. */
fun findAmount(text: String): Long? = amountInText.findAll(text)
    .filterNot { notPayment.containsMatchIn(text.substring(maxOf(0, it.range.first - 20), it.range.first)) }
    .firstNotNullOfOrNull { parsePaise(it.groupValues[1]) }

private val creditWords = Regex("""\b(credited|received|deposited|refunded)\b""", RegexOption.IGNORE_CASE)
private val debitWords = Regex("""\b(debited|paid|spent|sent|withdrawn|purchase)\b""", RegexOption.IGNORE_CASE)

/** "Rs 500 credited to your a/c" is income; "debited ... credited to shop@upi" is still a payment. */
fun looksLikeIncome(text: String): Boolean = creditWords.containsMatchIn(text) && !debitWords.containsMatchIn(text)

private val otp = Regex("""\b(OTP|one[- ]time password)\b""", RegexOption.IGNORE_CASE)

/** A completed debit or credit, not a promo ("get ₹100 cashback") or an OTP for one. */
fun looksLikeTransaction(text: String): Boolean =
    (debitWords.containsMatchIn(text) || creditWords.containsMatchIn(text)) && !otp.containsMatchIn(text)

/** A request from outside the app to open the add sheet; [id] makes each request distinct. */
data class AddRequest(val paise: Long?, val income: Boolean = false, val id: Long = System.nanoTime())
