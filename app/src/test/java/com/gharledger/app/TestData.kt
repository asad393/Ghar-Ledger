package com.gharledger.app

import com.gharledger.app.data.SyncStatus
import com.gharledger.app.data.TransactionEntity
import com.gharledger.app.data.TxType
import com.gharledger.app.domain.DefaultCategories
import java.time.LocalDate

object TestData {
    private var counter = 0

    fun day(y: Int, m: Int, d: Int): Long = LocalDate.of(y, m, d).toEpochDay()

    fun tx(
        categoryId: String,
        rupees: Long,
        date: Long = day(2026, 12, 10),
        id: String = "t" + (++counter),
        deleted: Boolean = false,
        updatedAt: Long = 1_000L,
        description: String = "",
    ): TransactionEntity {
        val cat = DefaultCategories.all.first { it.id == categoryId }
        return TransactionEntity(
            id = id,
            householdId = "h1",
            categoryId = cat.id,
            categoryName = cat.name,
            categoryIcon = cat.iconKey,
            type = cat.type,
            amountPaisa = rupees * 100,
            dateEpochDay = date,
            description = description,
            createdAt = 1_000L,
            updatedAt = updatedAt,
            createdBy = "u1",
            deleted = deleted,
            syncStatus = SyncStatus.PENDING,
        )
    }

    val EXPENSE = TxType.EXPENSE
}
