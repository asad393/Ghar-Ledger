package com.gharledger.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gharledger.app.data.AppDatabase
import com.gharledger.app.data.Prefs
import com.gharledger.app.data.LedgerRepository
import com.gharledger.app.data.TransactionDraft
import com.gharledger.app.domain.DefaultCategories
import com.gharledger.app.domain.LedgerCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a device/emulator: ./gradlew connectedDebugAndroidTest (not run by the CI workflow). */
@RunWith(AndroidJUnit4::class)
class TransactionDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: LedgerRepository

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).build()
        repo = LedgerRepository(db, Prefs(ctx))
    }

    @After fun tearDown() = db.close()

    @Test fun addEditDeleteRecalculatesBalance() = runTest {
        db.categoryDao().insertIgnore(DefaultCategories.all)
        val id = repo.save(TransactionDraft(DefaultCategories.MAINTENANCE, 500_000, 20_000), null)
        repo.save(TransactionDraft(DefaultCategories.PAYMENT_RECEIVED, 300_000, 20_000), null)
        assertEquals(200_000L, LedgerCalculator.totals(repo.transactions.first()).balancePaisa)

        repo.save(TransactionDraft(DefaultCategories.MAINTENANCE, 600_000, 20_000), id)
        assertEquals(300_000L, LedgerCalculator.totals(repo.transactions.first()).balancePaisa)

        repo.delete(id)
        assertEquals(-300_000L, LedgerCalculator.totals(repo.transactions.first()).balancePaisa)
        assertEquals(2, db.transactionDao().getAllIncludingDeleted().size) // tombstone kept for sync
    }
}
