package com.gharledger.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.gharledger.app.BuildConfig
import com.gharledger.app.domain.BackupFile
import com.gharledger.app.domain.Dates
import com.gharledger.app.sync.SyncPhase
import com.gharledger.app.ui.AppViewModel
import com.gharledger.app.ui.components.ConfirmDialog
import com.gharledger.app.ui.components.SimpleTopBar
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppViewModel, onOpenSync: () -> Unit, onOpenCategories: () -> Unit) {
    val theme by vm.themeMode.collectAsState()
    val name by vm.displayName.collectAsState()
    val sync by vm.syncState.collectAsState()
    val txs by vm.transactions.collectAsState()
    val scope = rememberCoroutineScope()
    var editName by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupFile?>(null) }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                vm.readBackup(uri)
                    .onSuccess { pendingRestore = it }
                    .onFailure { vm.toast(it.message ?: "Could not read backup") }
            }
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.exportCsv(uri, txs ?: emptyList())
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { SimpleTopBar("Settings") },
    ) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Group("You") {
                SettingRow(Icons.Rounded.Person, "Your name", name.ifBlank { "Not set — tap to add" }) { editName = true }
            }

            Group("Two-phone sync (optional)") {
                val subtitle = when (sync.phase) {
                    SyncPhase.OFF -> "Off — everything is saved on this phone"
                    SyncPhase.NEEDS_RESTART -> "Close and reopen the app to finish"
                    SyncPhase.SIGNED_OUT -> "Set up — sign in to start syncing"
                    SyncPhase.NO_HOUSEHOLD -> "Signed in — create or join a household"
                    SyncPhase.ERROR -> "Problem: ${sync.error}"
                    else -> "On · ${sync.householdName ?: "Household"}" +
                        (if (sync.lastSyncAt > 0) " · last sync ${Dates.dateTime(sync.lastSyncAt)}" else "")
                }
                SettingRow(Icons.Rounded.Sync, "Cloud sync", subtitle, onClick = onOpenSync)
            }

            Group("Appearance") {
                Column(Modifier.padding(16.dp)) {
                    Text("Theme", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.size(8.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        val opts = listOf("system" to "Auto", "light" to "Light", "dark" to "Dark")
                        opts.forEachIndexed { i, (key, label) ->
                            SegmentedButton(
                                selected = theme == key,
                                onClick = { vm.setTheme(key) },
                                shape = SegmentedButtonDefaults.itemShape(i, opts.size),
                            ) { Text(label) }
                        }
                    }
                }
            }

            Group("Categories") {
                SettingRow(Icons.Rounded.Category, "Manage categories", "Add your own categories", onClick = onOpenCategories)
            }

            Group("Backup & export") {
                SettingRow(Icons.Rounded.Backup, "Save backup file", "A JSON file you can keep in Google Drive or WhatsApp") {
                    backupLauncher.launch("ghar-ledger-backup-${Dates.fileStamp()}.json")
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                SettingRow(Icons.Rounded.Restore, "Restore from backup", "Adds missing entries — never creates duplicates") {
                    restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                SettingRow(Icons.Rounded.FileDownload, "Export all as CSV", "Open in Excel or Google Sheets") {
                    csvLauncher.launch("ghar-ledger-all-${Dates.fileStamp()}.csv")
                }
            }
            Text(
                "Cloud sync is not a backup. Save a backup file from time to time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            Group("About") {
                SettingRow(
                    Icons.Rounded.Info,
                    "Ghar Ledger ${BuildConfig.VERSION_NAME}",
                    "Your data stays on your phone unless you turn on cloud sync. No ads, no tracking.",
                    onClick = null,
                )
            }
            Spacer(Modifier.size(16.dp))
        }
    }

    if (editName) {
        var text by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { editName = false },
            title = { Text("Your name") },
            text = {
                Column {
                    Text("Shown next to the entries you add.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(value = text, onValueChange = { text = it.take(30) }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { vm.setDisplayName(text); editName = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editName = false }) { Text("Cancel") } },
        )
    }

    pendingRestore?.let { b ->
        val active = b.transactions.count { !it.deleted }
        ConfirmDialog(
            title = "Restore this backup?",
            message = "The file has $active entries (saved ${Dates.dateTime(b.exportedAt)}). Entries already on this phone are kept; " +
                "missing ones are added and older copies are updated. Nothing is duplicated.",
            confirmLabel = "Restore",
            onConfirm = {
                vm.importBackup(b)
                pendingRestore = null
            },
            onDismiss = { pendingRestore = null },
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
        )
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)?) {
    val rowContent: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onClick != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = RoundedCornerShape(22.dp)) { rowContent() }
    } else {
        rowContent()
    }
}
