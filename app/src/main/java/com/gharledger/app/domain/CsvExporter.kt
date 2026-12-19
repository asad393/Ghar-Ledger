package com.gharledger.app.domain

import com.gharledger.app.data.TransactionEntity
import com.gharledger.app.data.TxType
import java.time.LocalDate

object CsvExporter {
    private val HEADER = listOf(
        "Date", "Type", "Category", "Amount (PKR)", "Description", "Merchant", "Added by", "Details", "ID"
    )

    /** CSV text with a UTF-8 BOM so Excel opens Urdu/emoji text correctly. */
    fun export(transactions: List<TransactionEntity>): String {
        val sb = StringBuilder("\uFEFF")
        sb.append(HEADER.joinToString(",") { escape(it) }).append("\r\n")
        for (t in transactions.filter { !it.deleted }.sortedWith(compareBy({ it.dateEpochDay }, { it.createdAt }))) {
            val row = listOf(
                LocalDate.ofEpochDay(t.dateEpochDay).toString(),
                if (t.type == TxType.PAYMENT) "Payment received" else "Expense",
                t.categoryName,
                Money.toDecimal(t.amountPaisa),
                t.description,
                t.merchant,
                t.createdByName,
                t.details.replace("\n", " | "),
                t.id,
            )
            sb.append(row.joinToString(",") { escape(it) }).append("\r\n")
        }
        return sb.toString()
    }

    fun escape(value: String): String {
        // Prevent spreadsheet formula injection for text that starts with = + - @
        val safe = if (value.isNotEmpty() && value[0] in "=+@" ) "'$value" else value
        val needsQuotes = safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
