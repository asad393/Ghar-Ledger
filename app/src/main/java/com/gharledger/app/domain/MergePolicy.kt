package com.gharledger.app.domain

import com.gharledger.app.data.SyncStatus
import com.gharledger.app.data.TransactionEntity

/**
 * Conflict resolution for two-phone sync: per-transaction "last write wins".
 *
 * - Each transaction has a unique ID, so different transactions never collide
 *   and are never discarded.
 * - If both phones edited the SAME transaction, the edit with the later
 *   [TransactionEntity.updatedAt] wins on both phones.
 * - If the timestamps are exactly equal, a deterministic content comparison
 *   picks the same winner on both phones, so they always converge.
 * - Deletions are tombstones (deleted = true) and follow the same rule.
 */
object MergePolicy {

    sealed class Decision {
        /** Store the remote copy (marked SYNCED). */
        data class TakeRemote(val entity: TransactionEntity) : Decision()
        /** Keep the local copy; it must be (re)uploaded. */
        data object KeepLocal : Decision()
        /** Both copies are identical. */
        data object Same : Decision()
    }

    fun resolve(local: TransactionEntity?, remote: TransactionEntity): Decision {
        if (local == null) return Decision.TakeRemote(remote.copy(syncStatus = SyncStatus.SYNCED))
        if (remote.updatedAt > local.updatedAt) return Decision.TakeRemote(remote.copy(syncStatus = SyncStatus.SYNCED))
        if (remote.updatedAt < local.updatedAt) return Decision.KeepLocal
        val cmp = contentKey(remote).compareTo(contentKey(local))
        return when {
            cmp == 0 -> Decision.Same
            cmp > 0 -> Decision.TakeRemote(remote.copy(syncStatus = SyncStatus.SYNCED))
            else -> Decision.KeepLocal
        }
    }

    /** Next modification timestamp: always moves forward even if the clock is behind. */
    fun nextUpdatedAt(previous: Long, now: Long): Long = if (now > previous) now else previous + 1

    internal fun contentKey(t: TransactionEntity): String = listOf(
        if (t.deleted) "1" else "0",
        t.amountPaisa.toString().padStart(15, '0'),
        t.categoryId, t.type, t.dateEpochDay.toString(), t.description, t.merchant, t.details,
    ).joinToString("|")
}
