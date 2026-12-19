package com.gharledger.app.domain

import com.gharledger.app.TestData.tx
import com.gharledger.app.data.SyncStatus
import com.gharledger.app.domain.DefaultCategories.MAINTENANCE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MergePolicyTest {
    @Test fun newRemoteIsTaken() {
        val r = tx(MAINTENANCE, 100, id = "x")
        val d = MergePolicy.resolve(null, r)
        assertTrue(d is MergePolicy.Decision.TakeRemote)
        assertEquals(SyncStatus.SYNCED, (d as MergePolicy.Decision.TakeRemote).entity.syncStatus)
    }

    @Test fun newerRemoteWins() {
        val local = tx(MAINTENANCE, 100, id = "x", updatedAt = 10)
        val remote = local.copy(amountPaisa = 20_000, updatedAt = 20)
        assertTrue(MergePolicy.resolve(local, remote) is MergePolicy.Decision.TakeRemote)
    }

    @Test fun newerLocalIsKept() {
        val local = tx(MAINTENANCE, 100, id = "x", updatedAt = 30)
        val remote = local.copy(amountPaisa = 20_000, updatedAt = 20)
        assertEquals(MergePolicy.Decision.KeepLocal, MergePolicy.resolve(local, remote))
    }

    @Test fun identicalIsSame() {
        val local = tx(MAINTENANCE, 100, id = "x", updatedAt = 30)
        val remote = local.copy(syncStatus = SyncStatus.SYNCED)
        assertEquals(MergePolicy.Decision.Same, MergePolicy.resolve(local, remote))
    }

    @Test fun tieBreakConvergesOnBothPhones() {
        val a = tx(MAINTENANCE, 100, id = "x", updatedAt = 50)
        val b = a.copy(amountPaisa = 90_000)
        // Phone A has a, receives b. Phone B has b, receives a.
        val onA = MergePolicy.resolve(a, b)
        val onB = MergePolicy.resolve(b, a)
        val winnerOnA = if (onA is MergePolicy.Decision.TakeRemote) b.amountPaisa else a.amountPaisa
        val winnerOnB = if (onB is MergePolicy.Decision.TakeRemote) a.amountPaisa else b.amountPaisa
        assertEquals(winnerOnA, winnerOnB)
    }

    @Test fun deletionPropagatesWhenNewer() {
        val local = tx(MAINTENANCE, 100, id = "x", updatedAt = 10)
        val remoteDeleted = local.copy(deleted = true, updatedAt = 11)
        val d = MergePolicy.resolve(local, remoteDeleted) as MergePolicy.Decision.TakeRemote
        assertTrue(d.entity.deleted)
    }

    @Test fun timestampsAlwaysMoveForward() {
        assertEquals(101L, MergePolicy.nextUpdatedAt(previous = 100, now = 50))
        assertEquals(200L, MergePolicy.nextUpdatedAt(previous = 100, now = 200))
    }
}
