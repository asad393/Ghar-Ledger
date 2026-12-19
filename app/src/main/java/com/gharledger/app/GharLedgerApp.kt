package com.gharledger.app

import android.app.Application
import com.gharledger.app.data.AppDatabase
import com.gharledger.app.data.LedgerRepository
import com.gharledger.app.data.Prefs
import com.gharledger.app.domain.DefaultCategories
import com.gharledger.app.sync.CloudSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GharLedgerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }
}

/** Simple manual dependency container — no DI framework needed for an app this size. */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val prefs = Prefs(app)
    val db: AppDatabase = AppDatabase.create(app)
    val repo = LedgerRepository(db, prefs)
    val cloudSync = CloudSync(app, db, prefs, repo, appScope)

    fun start() {
        appScope.launch(Dispatchers.IO) {
            db.categoryDao().insertIgnore(DefaultCategories.all) // idempotent seeding
        }
        // Optional: does nothing unless Firebase has been configured.
        cloudSync.start()
    }
}
