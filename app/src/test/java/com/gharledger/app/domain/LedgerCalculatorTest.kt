package com.gharledger.app.domain

import com.gharledger.app.TestData.day
import com.gharledger.app.TestData.tx
import com.gharledger.app.data.TransactionEntity
import com.gharledger.app.domain.DefaultCategories.CAR_WASHER
import com.gharledger.app.domain.DefaultCategories.FOODPANDA
import com.gharledger.app.domain.DefaultCategories.MAINTENANCE
import com.gharledger.app.domain.DefaultCategories.PAYMENT_RECEIVED
import com.gharledger.app.domain.DefaultCategories.WASHERMAN
import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerCalculatorTest {

    /** The exact example from the requirements. */
    @Test fun specExampleOutstandingIs5000() {
        val list = listOf(
            tx(MAINTENANCE, 5_000),
            tx(WASHERMAN, 1_000),
            tx(FOODPANDA, 2_000),
            tx(PAYMENT_RECEIVED, 3_000),
        )
        val t = LedgerCalculator.totals(list)
        assertEquals(800_000L, t.expensesPaisa)
        assertEquals(300_000L, t.paymentsPaisa)
        assertEquals(500_000L, t.balancePaisa)
        assertEquals(BalanceStatus.OWED, LedgerCalculator.status(t.balancePaisa))
        assertEquals(4, t.count)
    }

    @Test fun overpaymentShowsAsAdvance() {
        val list = listOf(tx(MAINTENANCE, 1_000), tx(PAYMENT_RECEIVED, 1_500))
        val b = LedgerCalculator.totals(list).balancePaisa
        assertEquals(-50_000L, b)
        assertEquals(BalanceStatus.ADVANCE, LedgerCalculator.status(b))
    }

    @Test fun settledIsZero() {
        val list = listOf(tx(MAINTENANCE, 1_000), tx(PAYMENT_RECEIVED, 1_000))
        assertEquals(BalanceStatus.SETTLED, LedgerCalculator.status(LedgerCalculator.totals(list).balancePaisa))
    }

    @Test fun editingRecalculates() {
        val original = tx(MAINTENANCE, 5_000, id = "a")
        val other = tx(PAYMENT_RECEIVED, 1_000, id = "b")
        val edited = original.copy(amountPaisa = 6_000_00L)
        val before = LedgerCalculator.totals(listOf(original, other)).balancePaisa
        val after = LedgerCalculator.totals(listOf(edited, other)).balancePaisa
        assertEquals(400_000L, before)
        assertEquals(500_000L, after)
    }

    @Test fun deletedEntriesAreIgnored() {
        val list = listOf(tx(MAINTENANCE, 5_000), tx(WASHERMAN, 1_000, deleted = true))
        assertEquals(500_000L, LedgerCalculator.totals(list).balancePaisa)
        assertEquals(1, LedgerCalculator.totals(list).count)
    }

    @Test fun syncUpsertByIdDoesNotDoubleCount() {
        // Simulate the same transaction arriving twice (local + echo from cloud): storage is keyed by ID.
        val store = LinkedHashMap<String, TransactionEntity>()
        val t = tx(MAINTENANCE, 5_000, id = "same")
        store[t.id] = t
        store[t.id] = t.copy(syncStatus = "SYNCED")
        assertEquals(500_000L, LedgerCalculator.totals(store.values).balancePaisa)
    }

    @Test fun bothPhonesComputeSameBalanceRegardlessOfOrder() {
        val list = listOf(tx(MAINTENANCE, 5_000), tx(PAYMENT_RECEIVED, 2_000), tx(CAR_WASHER, 700))
        assertEquals(
            LedgerCalculator.totals(list).balancePaisa,
            LedgerCalculator.totals(list.reversed()).balancePaisa,
        )
    }

    @Test fun dateRangeAndBroughtForward() {
        val nov = tx(MAINTENANCE, 4_000, date = day(2026, 11, 20))
        val novPay = tx(PAYMENT_RECEIVED, 1_000, date = day(2026, 11, 25))
        val dec = tx(WASHERMAN, 1_000, date = day(2026, 12, 3))
        val list = listOf(nov, novPay, dec)
        val decFrom = day(2026, 12, 1)
        val decTo = day(2026, 12, 31)
        assertEquals(100_000L, LedgerCalculator.totals(list, decFrom, decTo).expensesPaisa)
        assertEquals(300_000L, LedgerCalculator.broughtForward(list, decFrom))
        assertEquals(400_000L, LedgerCalculator.totals(list).balancePaisa)
    }

    @Test fun categoryTotalsGroupCorrectly() {
        val list = listOf(tx(FOODPANDA, 1_200), tx(FOODPANDA, 800), tx(MAINTENANCE, 5_000))
        val cats = LedgerCalculator.categoryTotals(list)
        assertEquals(MAINTENANCE, cats[0].categoryId)
        assertEquals(200_000L, cats.first { it.categoryId == FOODPANDA }.totalPaisa)
        assertEquals(2, cats.first { it.categoryId == FOODPANDA }.count)
    }
}
