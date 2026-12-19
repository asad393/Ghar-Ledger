package com.gharledger.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Transaction types. Expenses increase what is owed; payments decrease it. */
object TxType {
    const val EXPENSE = "EXPENSE"
    const val PAYMENT = "PAYMENT"
}

/** Per-row synchronisation status. */
object SyncStatus {
    /** Changed on this phone and not yet confirmed by the cloud (or cloud sync is off). */
    const val PENDING = "PENDING"
    /** Confirmed identical to the cloud copy. */
    const val SYNCED = "SYNCED"
}

const val LOCAL_HOUSEHOLD = "local"
const val LOCAL_USER = "local"

/**
 * One ledger entry. Amounts are stored as integer paisa (1 PKR = 100 paisa) —
 * never floating point. Deleting sets [deleted] = true (a "tombstone") so the
 * deletion can be synchronised to the other phone.
 */
@Serializable
@Entity(
    tableName = "transactions",
    indices = [Index("householdId"), Index("dateEpochDay"), Index("syncStatus")]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val categoryId: String,
    val categoryName: String,
    val categoryIcon: String,
    val type: String,
    val amountPaisa: Long,
    val dateEpochDay: Long,
    val description: String = "",
    val merchant: String = "",
    val details: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val createdBy: String,
    val createdByName: String = "",
    val deleted: Boolean = false,
    val syncStatus: String = SyncStatus.PENDING,
)

@Serializable
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconKey: String,
    val type: String,
    val builtIn: Boolean = false,
    val sortOrder: Int = 100,
    val archived: Boolean = false,
)
