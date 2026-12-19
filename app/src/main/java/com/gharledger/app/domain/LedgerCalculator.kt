package com.gharledger.app.domain

import com.gharledger.app.data.TransactionEntity
import com.gharledger.app.data.TxType

data class LedgerTotals(
    val expensesPaisa: Long,
    val paymentsPaisa: Long,
    val count: Int,
) {
    /** Outstanding = expenses − payments. Negative means an advance/credit. */
    val balancePaisa: Long get() = Math.subtractExact(expensesPaisa, paymentsPaisa)
}

data class CategoryTotal(
    val categoryId: String,
    val categoryName: String,
    val iconKey: String,
    val type: String,
    val totalPaisa: Long,
    val count: Int,
)

enum class BalanceStatus { OWED, ADVANCE, SETTLED }

/**
 * The accounting engine. Every figure is recalculated from the transaction
 * records — there is no stored "balance" field that could drift.
 */
object LedgerCalculator {

    fun totals(
        transactions: Iterable<TransactionEntity>,
        fromEpochDay: Long? = null,
        toEpochDay: Long? = null,
    ): LedgerTotals {
        var exp = 0L
        var pay = 0L
        var count = 0
        for (t in transactions) {
            if (!include(t, fromEpochDay, toEpochDay)) continue
            when (t.type) {
                TxType.EXPENSE -> exp = Math.addExact(exp, t.amountPaisa)
                TxType.PAYMENT -> pay = Math.addExact(pay, t.amountPaisa)
                else -> continue
            }
            count++
        }
        return LedgerTotals(exp, pay, count)
    }

    /** Balance carried in from before [fromEpochDay]. */
    fun broughtForward(transactions: Iterable<TransactionEntity>, fromEpochDay: Long): Long =
        totals(transactions, null, fromEpochDay - 1).balancePaisa

    fun categoryTotals(
        transactions: Iterable<TransactionEntity>,
        fromEpochDay: Long? = null,
        toEpochDay: Long? = null,
    ): List<CategoryTotal> {
        val map = LinkedHashMap<String, CategoryTotal>()
        for (t in transactions) {
            if (!include(t, fromEpochDay, toEpochDay)) continue
            val cur = map[t.categoryId]
            map[t.categoryId] = if (cur == null) {
                CategoryTotal(t.categoryId, t.categoryName, t.categoryIcon, t.type, t.amountPaisa, 1)
            } else {
                cur.copy(totalPaisa = Math.addExact(cur.totalPaisa, t.amountPaisa), count = cur.count + 1)
            }
        }
        return map.values.sortedByDescending { it.totalPaisa }
    }

    fun status(balancePaisa: Long): BalanceStatus = when {
        balancePaisa > 0 -> BalanceStatus.OWED
        balancePaisa < 0 -> BalanceStatus.ADVANCE
        else -> BalanceStatus.SETTLED
    }

    private fun include(t: TransactionEntity, from: Long?, to: Long?): Boolean {
        if (t.deleted) return false
        if (from != null && t.dateEpochDay < from) return false
        if (to != null && t.dateEpochDay > to) return false
        return true
    }
}
