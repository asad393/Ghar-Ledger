package com.gharledger.app.receipt

import com.gharledger.app.domain.Money
import java.time.LocalDate
import java.time.Month

data class ReceiptItem(val name: String, val quantity: Int, val pricePaisa: Long)

data class ParsedReceipt(
    val parserId: String,
    val merchant: String,
    val dateEpochDay: Long?,
    val items: List<ReceiptItem>,
    val subtotalPaisa: Long?,
    val discountPaisa: Long?,
    val deliveryPaisa: Long?,
    val otherChargesPaisa: Long?,
    val totalPaisa: Long?,
)

/**
 * A receipt format. Add new shops (Daraz, Careem, grocery receipts...) by
 * implementing this interface and registering it in [ReceiptParsers].
 */
interface ReceiptParser {
    val id: String
    val displayName: String
    /** Category the confirmed receipt should be saved under. */
    val categoryId: String
    fun canParse(lines: List<String>): Boolean
    fun parse(lines: List<String>): ParsedReceipt
}

object ReceiptParsers {
    val all: List<ReceiptParser> = listOf(FoodpandaReceiptParser)
    fun pick(lines: List<String>): ReceiptParser = all.firstOrNull { it.canParse(lines) } ?: FoodpandaReceiptParser
}

/** Heuristic parser for Foodpanda order screenshots (OCR text). Results are ALWAYS reviewed by the user. */
object FoodpandaReceiptParser : ReceiptParser {
    override val id = "foodpanda"
    override val displayName = "Foodpanda"
    override val categoryId = "foodpanda"

    private val AMOUNT = Regex("(?i)(?:rs\\.?|pkr|₨)\\s*(-?\\s*[0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val BARE_AMOUNT_LINE = Regex("(?i)^\\s*-?\\s*(?:rs\\.?|pkr|₨)?\\s*-?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*$")
    private val TRAILING_NUMBER = Regex("\\s([0-9][0-9,]*\\.[0-9]{2})\\s*$")
    private val QTY_ITEM = Regex("^\\s*(\\d{1,2})\\s*[xX×]\\s*(.+?)\\s*$")
    private val ORDER_FROM = Regex("(?i)(?:your order from|order from|ordered from|restaurant)\\s*[:\\-]?\\s*(.+)")
    private val MONTHS = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
    )
    private val DATE_DMY_TEXT = Regex("(?i)\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?,?\\s+(\\d{4})\\b")
    private val DATE_MDY_TEXT = Regex("(?i)\\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?,?\\s+(\\d{4})\\b")
    private val DATE_ISO = Regex("\\b(\\d{4})-(\\d{1,2})-(\\d{1,2})\\b")
    private val DATE_NUMERIC = Regex("\\b(\\d{1,2})[/.\\-](\\d{1,2})[/.\\-](\\d{4})\\b")

    private val SKIP_MERCHANT = listOf(
        "foodpanda", "order", "receipt", "delivered", "summary", "thank", "invoice", "details",
        "track", "help", "rate", "paid", "payment", "cash", "card", "total", "delivery", "pickup",
    )

    override fun canParse(lines: List<String>): Boolean =
        lines.any { it.contains("foodpanda", ignoreCase = true) || it.contains("panda", ignoreCase = true) }

    override fun parse(lines: List<String>): ParsedReceipt {
        val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }
        var subtotal: Long? = null
        var discount: Long? = null
        var delivery: Long? = null
        var other: Long? = null
        var total: Long? = null
        val items = mutableListOf<ReceiptItem>()
        val consumed = HashSet<Int>()

        for (i in clean.indices) {
            if (i in consumed) continue
            val line = clean[i]
            val l = line.lowercase()
            val kind = classify(l)
            if (kind != null) {
                var amt = amountIn(line)
                if (amt == null && i + 1 < clean.size && classify(clean[i + 1].lowercase()) == null) {
                    amt = bareAmount(clean[i + 1])
                    if (amt != null) consumed.add(i + 1)
                }
                if (amt != null) {
                    when (kind) {
                        Kind.SUBTOTAL -> if (subtotal == null) subtotal = amt
                        Kind.DISCOUNT -> discount = (discount ?: 0L) + amt
                        Kind.DELIVERY -> delivery = (delivery ?: 0L) + amt
                        Kind.CHARGE -> other = (other ?: 0L) + amt
                        Kind.TOTAL -> total = amt // last "total" line wins (usually the grand total)
                    }
                }
                continue
            }
            val m = QTY_ITEM.find(line)
            if (m != null) {
                val qty = m.groupValues[1].toIntOrNull() ?: 1
                var rest = m.groupValues[2]
                var price = amountIn(rest)
                if (price != null) {
                    rest = AMOUNT.replace(rest, "").trim()
                } else {
                    val tn = TRAILING_NUMBER.find(" $rest")
                    if (tn != null) {
                        price = Money.parseToPaisa(tn.groupValues[1])
                        rest = rest.removeSuffix(tn.groupValues[1]).trim()
                    }
                }
                if (price == null) {
                    for (j in (i + 1)..minOf(i + 2, clean.size - 1)) {
                        if (j in consumed) continue
                        if (classify(clean[j].lowercase()) != null || QTY_ITEM.matches(clean[j])) break
                        val b = bareAmount(clean[j])
                        if (b != null) { price = b; consumed.add(j); break }
                    }
                }
                val name = rest.trim().trim('-', '·', ':').trim()
                if (name.isNotEmpty() && name.any { it.isLetter() }) {
                    items.add(ReceiptItem(name, qty.coerceIn(1, 99), price ?: 0L))
                }
            }
        }

        if (total == null) {
            total = clean.mapNotNull { amountIn(it) }.maxOrNull()
        }
        if (subtotal == null && items.isNotEmpty() && items.all { it.pricePaisa > 0 }) {
            subtotal = items.sumOf { it.pricePaisa }
        }

        return ParsedReceipt(
            parserId = id,
            merchant = findMerchant(clean),
            dateEpochDay = findDate(clean),
            items = items,
            subtotalPaisa = subtotal,
            discountPaisa = discount,
            deliveryPaisa = delivery,
            otherChargesPaisa = other,
            totalPaisa = total,
        )
    }

    private enum class Kind { SUBTOTAL, DISCOUNT, DELIVERY, CHARGE, TOTAL }

    private fun classify(l: String): Kind? = when {
        l.contains("subtotal") || l.contains("sub total") || l.contains("sub-total") || l.contains("items total") -> Kind.SUBTOTAL
        l.contains("discount") || l.contains("voucher") || l.contains("promo") || l.contains("coupon") ||
            l.contains("you saved") || l.contains("saving") -> Kind.DISCOUNT
        l.contains("delivery fee") || l.contains("delivery charge") || l.contains("delivery cost") ||
            (l.startsWith("delivery") && AMOUNT.containsMatchIn(l)) -> Kind.DELIVERY
        l.contains("total") || l.contains("amount paid") || l.contains("you paid") || l.contains("paid with") -> Kind.TOTAL
        l.contains("tax") || l.contains("gst") || l.contains(" vat") || l.startsWith("vat") ||
            l.contains("service fee") || l.contains("platform fee") || l.contains("small order") ||
            l.contains("packaging") || l.contains("rider tip") || l.contains("surcharge") -> Kind.CHARGE
        else -> null
    }

    internal fun amountIn(line: String): Long? {
        val m = AMOUNT.findAll(line).lastOrNull() ?: return null
        return Money.parseToPaisa(m.groupValues[1].replace("-", "").replace(" ", ""))
    }

    private fun bareAmount(line: String): Long? {
        val m = BARE_AMOUNT_LINE.find(line) ?: return null
        return Money.parseToPaisa(m.groupValues[1])
    }

    private fun findMerchant(lines: List<String>): String {
        for (l in lines) {
            val m = ORDER_FROM.find(l)
            if (m != null) {
                val name = AMOUNT.replace(m.groupValues[1], "").trim()
                if (name.length in 2..60) return name
            }
        }
        for (l in lines.take(10)) {
            val lower = l.lowercase()
            if (l.length !in 3..40) continue
            if (l.count { it.isLetter() } < 3) continue
            if (AMOUNT.containsMatchIn(l) || l.any { it.isDigit() }) continue
            if (SKIP_MERCHANT.any { lower.contains(it) }) continue
            return l
        }
        return ""
    }

    internal fun findDate(lines: List<String>): Long? {
        for (l in lines) {
            DATE_DMY_TEXT.find(l)?.let { m ->
                toDate(m.groupValues[3], MONTHS[m.groupValues[2].lowercase().take(3)], m.groupValues[1])?.let { return it }
            }
            DATE_MDY_TEXT.find(l)?.let { m ->
                toDate(m.groupValues[3], MONTHS[m.groupValues[1].lowercase().take(3)], m.groupValues[2])?.let { return it }
            }
            DATE_ISO.find(l)?.let { m ->
                toDate(m.groupValues[1], m.groupValues[2].toIntOrNull(), m.groupValues[3])?.let { return it }
            }
            DATE_NUMERIC.find(l)?.let { m ->
                // Pakistan uses day/month/year
                toDate(m.groupValues[3], m.groupValues[2].toIntOrNull(), m.groupValues[1])?.let { return it }
            }
        }
        return null
    }

    private fun toDate(year: String, month: Int?, day: String): Long? {
        val y = year.toIntOrNull() ?: return null
        val d = day.toIntOrNull() ?: return null
        if (month == null || month !in 1..12 || y !in 2000..2100) return null
        return try {
            LocalDate.of(y, Month.of(month), d).toEpochDay()
        } catch (e: Exception) {
            null
        }
    }
}
