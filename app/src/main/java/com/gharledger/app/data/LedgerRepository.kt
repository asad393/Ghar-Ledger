package com.gharledger.app.data

import com.gharledger.app.domain.BackupFile
import com.gharledger.app.domain.MergePolicy
import com.gharledger.app.domain.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext
import java.util.UUID

data class TransactionDraft(
    val categoryId: String,
    val amountPaisa: Long,
    val dateEpochDay: Long,
    val description: String = "",
    val merchant: String = "",
    val details: String = "",
)

data class ImportResult(val added: Int, val updated: Int, val skipped: Int)

/** Single entry point for reading and changing ledger data. Room is the source of truth. */
class LedgerRepository(private val db: AppDatabase, private val prefs: Prefs) {
    private val txDao = db.transactionDao()
    private val catDao = db.categoryDao()

    val transactions: Flow<List<TransactionEntity>> = txDao.observeActive()
    val categories: Flow<List<CategoryEntity>> = catDao.observeActive()
    val pendingCount: Flow<Int> = txDao.observePendingCount()

    private val _localChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    /** Emits whenever the user changes data on this phone (sync listens to upload). */
    val localChanges: SharedFlow<Unit> = _localChanges

    fun observeTransaction(id: String): Flow<TransactionEntity?> = txDao.observeById(id)
    suspend fun getTransaction(id: String): TransactionEntity? = withContext(Dispatchers.IO) { txDao.getById(id) }
    suspend fun allCategories(): List<CategoryEntity> = withContext(Dispatchers.IO) { catDao.getAll() }
    suspend fun allTransactionsIncludingDeleted(): List<TransactionEntity> =
        withContext(Dispatchers.IO) { txDao.getAllIncludingDeleted() }

    suspend fun save(draft: TransactionDraft, existingId: String?): String = withContext(Dispatchers.IO) {
        require(draft.amountPaisa in 1..Money.MAX_PAISA) { "Please enter a valid amount." }
        val cat = catDao.getById(draft.categoryId) ?: throw IllegalArgumentException("Please choose a category.")
        val now = System.currentTimeMillis()
        val existing = existingId?.let { txDao.getById(it) }
        val entity = if (existing == null) {
            TransactionEntity(
                id = UUID.randomUUID().toString(),
                householdId = prefs.householdId ?: LOCAL_HOUSEHOLD,
                categoryId = cat.id,
                categoryName = cat.name,
                categoryIcon = cat.iconKey,
                type = cat.type,
                amountPaisa = draft.amountPaisa,
                dateEpochDay = draft.dateEpochDay,
                description = draft.description.trim(),
                merchant = draft.merchant.trim(),
                details = draft.details.trim(),
                createdAt = now,
                updatedAt = now,
                createdBy = prefs.userId ?: LOCAL_USER,
                createdByName = prefs.displayName.value,
                deleted = false,
                syncStatus = SyncStatus.PENDING,
            )
        } else {
            existing.copy(
                categoryId = cat.id,
                categoryName = cat.name,
                categoryIcon = cat.iconKey,
                type = cat.type,
                amountPaisa = draft.amountPaisa,
                dateEpochDay = draft.dateEpochDay,
                description = draft.description.trim(),
                merchant = draft.merchant.trim(),
                details = draft.details.trim(),
                updatedAt = MergePolicy.nextUpdatedAt(existing.updatedAt, now),
                syncStatus = SyncStatus.PENDING,
            )
        }
        txDao.upsert(entity)
        _localChanges.tryEmit(Unit)
        entity.id
    }

    /** Soft delete (tombstone) so the deletion reaches the other phone. */
    suspend fun delete(id: String): Unit = withContext(Dispatchers.IO) {
        val existing = txDao.getById(id) ?: return@withContext
        txDao.upsert(
            existing.copy(
                deleted = true,
                updatedAt = MergePolicy.nextUpdatedAt(existing.updatedAt, System.currentTimeMillis()),
                syncStatus = SyncStatus.PENDING,
            )
        )
        _localChanges.tryEmit(Unit)
        Unit
    }

    suspend fun addCategory(name: String, type: String, iconKey: String): Unit = withContext(Dispatchers.IO) {
        val clean = name.trim().take(40)
        require(clean.isNotEmpty()) { "Please enter a category name." }
        val existing = catDao.getAll()
        require(existing.none { it.name.equals(clean, ignoreCase = true) && !it.archived }) { "This category already exists." }
        catDao.upsert(
            CategoryEntity(
                id = "custom_" + UUID.randomUUID().toString().take(8),
                name = clean,
                iconKey = iconKey,
                type = type,
                builtIn = false,
                sortOrder = 50 + existing.size,
            )
        )
    }

    suspend fun archiveCategory(id: String): Unit = withContext(Dispatchers.IO) {
        val c = catDao.getById(id) ?: return@withContext
        if (!c.builtIn) catDao.upsert(c.copy(archived = true))
    }

    /** Makes sure a category referenced by a synced/imported transaction exists on this phone. */
    suspend fun ensureCategory(t: TransactionEntity) {
        if (catDao.getById(t.categoryId) == null) {
            catDao.insertIgnore(
                listOf(CategoryEntity(t.categoryId, t.categoryName, t.categoryIcon, t.type, false, 90))
            )
        }
    }

    /** Restores a backup without creating duplicates (matched by transaction ID). */
    suspend fun importBackup(backup: BackupFile): ImportResult = withContext(Dispatchers.IO) {
        catDao.insertIgnore(backup.categories)
        val household = prefs.householdId ?: LOCAL_HOUSEHOLD
        var added = 0
        var updated = 0
        var skipped = 0
        for (incoming in backup.transactions) {
            val local = txDao.getById(incoming.id)
            when {
                local == null -> {
                    ensureCategory(incoming)
                    txDao.upsert(incoming.copy(householdId = household, syncStatus = SyncStatus.PENDING))
                    added++
                }
                incoming.updatedAt > local.updatedAt -> {
                    ensureCategory(incoming)
                    txDao.upsert(incoming.copy(householdId = household, syncStatus = SyncStatus.PENDING))
                    updated++
                }
                else -> skipped++
            }
        }
        _localChanges.tryEmit(Unit)
        ImportResult(added, updated, skipped)
    }
}
