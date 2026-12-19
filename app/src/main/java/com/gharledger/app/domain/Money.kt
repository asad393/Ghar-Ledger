package com.gharledger.app.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Exact money handling in integer paisa (1 PKR = 100 paisa). No floating point. */
object Money {
    /** Upper limit: PKR 10 billion — protects against typos and overflow. */
    const val MAX_PAISA: Long = 1_000_000_000_000L

    /**
     * Parses user/OCR text such as "1,250", "Rs. 1,250.50", "PKR 99" into paisa.
     * Returns null for empty, negative, malformed or over-precise input.
     */
    fun parseToPaisa(input: String): Long? {
        var s = input.trim()
        s = s.replace(Regex("(?i)pkr|rs\\.?|₨"), "")
        s = s.replace(",", "").replace(" ", "").trim()
        if (s.isEmpty()) return null
        if (!Regex("^[0-9]+(\\.[0-9]+)?$").matches(s)) return null
        val bd: BigDecimal = s.toBigDecimalOrNull() ?: return null
        return try {
            val paisa = bd.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
            if (paisa < 0 || paisa > MAX_PAISA) null else paisa
        } catch (e: ArithmeticException) {
            null // more than 2 decimal places, or too large
        }
    }

    /** Formats paisa as "PKR 14,450" or "PKR 1,250.50". */
    fun format(paisa: Long, withPrefix: Boolean = true): String {
        val negative = paisa < 0
        val abs = if (negative) -paisa else paisa
        val rupees = abs / 100
        val rem = abs % 100
        val body = if (rem == 0L) group(rupees) else group(rupees) + "." + rem.toString().padStart(2, '0')
        val text = if (withPrefix) "PKR $body" else body
        return if (negative) "-$text" else text
    }

    /** Value suitable for an editable text field, e.g. "1250" or "1250.5". */
    fun toInput(paisa: Long): String {
        if (paisa % 100 == 0L) return (paisa / 100).toString()
        val rem = (paisa % 100).toString().padStart(2, '0').trimEnd('0')
        return "${paisa / 100}.$rem"
    }

    /** Plain decimal for CSV, e.g. "1250.00". */
    fun toDecimal(paisa: Long): String = BigDecimal.valueOf(paisa, 2).toPlainString()

    private fun group(n: Long): String {
        val s = n.toString()
        val sb = StringBuilder()
        for (i in s.indices) {
            if (i > 0 && (s.length - i) % 3 == 0) sb.append(',')
            sb.append(s[i])
        }
        return sb.toString()
    }
}
