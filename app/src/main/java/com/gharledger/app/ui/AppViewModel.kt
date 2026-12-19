package com.gharledger.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gharledger.app.AppContainer
import com.gharledger.app.data.CategoryEntity
import com.gharledger.app.data.TransactionDraft
import com.gharledger.app.data.TransactionEntity
import com.gharledger.app.domain.BackupCodec
import com.gharledger.app.domain.BackupFile
import com.gharledger.app.domain.CsvExporter
import com.gharledger.app.receipt.ReceiptTextReader
import com.gharledger.app.sync.FirebaseConfig
import com.gharledger.app.sync.FirebaseConfigParser
import com.gharledger.app.sync.SyncState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One shared ViewModel for the whole app (it is small). */
class AppViewModel(private val c: AppContainer) : ViewModel() {

    /** null while the database is loading for the first time. */
    val transactions: StateFlow<List<TransactionEntity>?> = c.repo.transactions
        .map<List<TransactionEntity>, List<TransactionEntity>?> { it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val categories: StateFlow<List<CategoryEntity>> =
        c.repo.categories.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pendingCount: StateFlow<Int> = c.repo.pendingCount.stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val syncState: StateFlow<SyncState> = c.cloudSync.state
    val themeMode: StateFlow<String> = c.prefs.themeMode
    val displayName: StateFlow<String> = c.prefs.displayName

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    fun toast(msg: String) {
        _messages.tryEmit(msg)
    }

    fun observeTransaction(id: String): Flow<TransactionEntity?> = c.repo.observeTransaction(id)
    suspend fun getTransaction(id: String): TransactionEntity? = c.repo.getTransaction(id)

    fun save(draft: TransactionDraft, existingId: String?, onSaved: () -> Unit) {
        viewModelScope.launch {
            try {
                c.repo.save(draft, existingId)
                toast(if (existingId == null) "Saved" else "Changes saved")
                onSaved()
            } catch (e: Exception) {
                toast(e.message ?: "Could not save")
            }
        }
    }

    fun delete(id: String, onDone: () -> Unit) {
        viewModelScope.launch {
            c.repo.delete(id)
            toast("Deleted")
            onDone()
        }
    }

    fun addCategory(name: String, type: String, iconKey: String, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                c.repo.addCategory(name, type, iconKey)
                onDone()
            } catch (e: Exception) {
                toast(e.message ?: "Could not add category")
            }
        }
    }

    fun archiveCategory(id: String) {
        viewModelScope.launch { c.repo.archiveCategory(id) }
    }

    fun setTheme(mode: String) = c.prefs.setThemeMode(mode)
    fun setDisplayName(name: String) = c.prefs.setDisplayName(name)

    // ---------------------------------------------------------------- files

    fun exportCsv(uri: Uri, list: List<TransactionEntity>) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    c.app.contentResolver.openOutputStream(uri)?.use { it.write(CsvExporter.export(list).toByteArray(Charsets.UTF_8)) }
                        ?: error("Could not open file")
                }
                toast("CSV exported (${list.size} entries)")
            } catch (e: Exception) {
                toast("Export failed: ${e.message}")
            }
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val count = withContext(Dispatchers.IO) {
                    val backup = BackupFile(
                        exportedAt = System.currentTimeMillis(),
                        categories = c.repo.allCategories(),
                        transactions = c.repo.allTransactionsIncludingDeleted(),
                    )
                    c.app.contentResolver.openOutputStream(uri)?.use {
                        it.write(BackupCodec.encode(backup).toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open file")
                    backup.transactions.count { !it.deleted }
                }
                toast("Backup saved ($count entries)")
            } catch (e: Exception) {
                toast("Backup failed: ${e.message}")
            }
        }
    }

    suspend fun readBackup(uri: Uri): Result<BackupFile> = withContext(Dispatchers.IO) {
        try {
            val text = c.app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: error("Could not open file")
            Result.success(BackupCodec.decode(text))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun importBackup(backup: BackupFile) {
        viewModelScope.launch {
            try {
                val r = c.repo.importBackup(backup)
                toast("Restored: ${r.added} added, ${r.updated} updated, ${r.skipped} already up to date")
            } catch (e: Exception) {
                toast("Restore failed: ${e.message}")
            }
        }
    }

    suspend fun readReceipt(uri: Uri): List<String> = withContext(Dispatchers.Default) {
        ReceiptTextReader(c.app).readRows(uri)
    }

    // ---------------------------------------------------------------- cloud sync (optional)

    val cloud get() = c.cloudSync

    suspend fun importFirebaseFile(uri: Uri): Result<FirebaseConfig> = withContext(Dispatchers.IO) {
        try {
            val text = c.app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: error("Could not open file")
            val cfg = FirebaseConfigParser.parseGoogleServicesJson(text, c.app.packageName)
                ?: error("This is not a valid google-services.json file.")
            val pkgs = FirebaseConfigParser.packageNames(text)
            if (pkgs.isNotEmpty() && c.app.packageName !in pkgs) {
                error("This file is for \"${pkgs.first()}\". Register the Android app with package name ${c.app.packageName} in Firebase and download the file again.")
            }
            Result.success(cfg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun applyFirebaseConfig(cfg: FirebaseConfig) = c.cloudSync.applyConfig(cfg)
}
