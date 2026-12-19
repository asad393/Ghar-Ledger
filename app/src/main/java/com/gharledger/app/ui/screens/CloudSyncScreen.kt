package com.gharledger.app.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Share as ShareIcon
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gharledger.app.domain.Dates
import com.gharledger.app.sync.FirebaseConfig
import com.gharledger.app.sync.SyncPhase
import com.gharledger.app.sync.SyncState
import com.gharledger.app.ui.AppViewModel
import com.gharledger.app.ui.components.BackTopBar
import com.gharledger.app.ui.components.ConfirmDialog
import com.gharledger.app.ui.components.InfoCard
import com.gharledger.app.util.Share
import kotlinx.coroutines.launch
import kotlin.system.exitProcess

@Composable
fun CloudSyncScreen(vm: AppViewModel, onBack: () -> Unit) {
    val state by vm.syncState.collectAsState()
    val pending by vm.pendingCount.collectAsState()

    Scaffold(topBar = { BackTopBar("Cloud sync", onBack) }) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatusCard(state, pending)
            when (state.phase) {
                SyncPhase.OFF -> SetupSection(vm)
                SyncPhase.NEEDS_RESTART -> RestartSection()
                SyncPhase.SIGNED_OUT -> SignInSection(vm, state)
                SyncPhase.NO_HOUSEHOLD -> HouseholdSection(vm, state)
                else -> ConnectedSection(vm, state)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusCard(s: SyncState, pending: Int) {
    val (icon, title, text) = when (s.phase) {
        SyncPhase.OFF -> Triple(
            Icons.Rounded.PhoneAndroid, "Sync is off",
            s.error ?: "Ghar Ledger works fully on this phone. Turn on sync only if you want both phones to share one ledger.",
        )
        SyncPhase.NEEDS_RESTART -> Triple(Icons.Rounded.ErrorOutline, "Restart needed", "Close and reopen the app to apply the new Firebase settings.")
        SyncPhase.SIGNED_OUT -> Triple(Icons.Rounded.CloudOff, "Ready to connect", "Firebase is set up${s.projectId?.let { " ($it)" } ?: ""}. Sign in or create an account.")
        SyncPhase.NO_HOUSEHOLD -> Triple(Icons.Rounded.CloudOff, "Signed in as ${s.email}", "Now create a household, or join your partner's with an invitation code.")
        SyncPhase.SYNCING -> Triple(Icons.Rounded.Sync, "Syncing…", "Uploading ${s.uploading} change(s).")
        SyncPhase.SYNCED -> Triple(
            Icons.Rounded.CloudDone,
            if (pending > 0) "$pending change(s) waiting" else "All synced",
            "Household: ${s.householdName ?: "—"}" + (if (s.lastSyncAt > 0) "\nLast sync: ${Dates.dateTime(s.lastSyncAt)}" else ""),
        )
        SyncPhase.OFFLINE -> Triple(
            Icons.Rounded.CloudOff, "Offline",
            "Entries are saved on this phone and will sync automatically when internet returns." + (if (pending > 0) "\n$pending change(s) waiting." else ""),
        )
        SyncPhase.ERROR -> Triple(Icons.Rounded.ErrorOutline, "Sync problem", s.error ?: "Unknown error. Your entries are safe on this phone.")
    }
    InfoCard {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (s.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun SetupSection(vm: AppViewModel) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var appId by rememberSaveable { mutableStateOf("") }
    var projectId by rememberSaveable { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            vm.importFirebaseFile(uri)
                .onSuccess { vm.applyFirebaseConfig(it); error = null }
                .onFailure { error = it.message }
        }
    }

    Text("Step 1 — connect your Firebase project", style = MaterialTheme.typography.titleMedium)
    Text(
        "Follow the Firebase setup guide (docs/FIREBASE_SETUP.md). Download google-services.json to this phone, then choose it here.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Button(
        onClick = { launcher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        Icon(Icons.Rounded.UploadFile, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Choose google-services.json")
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    TextButton(onClick = { manual = !manual }) { Text(if (manual) "Hide manual entry" else "Or type the values manually") }
    if (manual) {
        OutlinedTextField(apiKey, { apiKey = it.trim() }, label = { Text("API key (current_key)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(appId, { appId = it.trim() }, label = { Text("App ID (mobilesdk_app_id)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(projectId, { projectId = it.trim() }, label = { Text("Project ID (project_id)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        val cfg = FirebaseConfig(apiKey, appId, projectId)
        FilledTonalButton(onClick = { vm.applyFirebaseConfig(cfg) }, enabled = cfg.isValid, modifier = Modifier.fillMaxWidth()) {
            Text("Save and connect")
        }
    }
    Text(
        "Firebase's free Spark plan is enough. No credit card is needed. Receipt screenshots are never uploaded.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun RestartSection() {
    val context = LocalContext.current
    Button(
        onClick = {
            (context as? Activity)?.finishAffinity()
            exitProcess(0)
        },
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(18.dp),
    ) { Text("Close app now") }
    Text("Then open Ghar Ledger again from your home screen.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun SignInSection(vm: AppViewModel, s: SyncState) {
    val scope = rememberCoroutineScope()
    var create by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf(vm.displayName.value) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        SegmentedButton(selected = !create, onClick = { create = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Sign in") }
        SegmentedButton(selected = create, onClick = { create = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Create account") }
    }
    if (create) {
        OutlinedTextField(
            name, { name = it.take(30) }, label = { Text("Your name") }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    OutlinedTextField(
        email, { email = it.trim() }, label = { Text("Email") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        password, { password = it }, label = { Text("Password (at least 6 characters)") }, singleLine = true,
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { show = !show }) {
                Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = if (show) "Hide password" else "Show password")
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    info?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
    Button(
        onClick = {
            error = null
            scope.launch {
                val r = if (create) vm.cloud.signUp(name, email, password) else vm.cloud.signIn(email, password)
                r.onFailure { error = it.message }
            }
        },
        enabled = !s.busy && email.contains("@") && password.length >= 6 && (!create || name.isNotBlank()),
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(18.dp),
    ) { Text(if (create) "Create account" else "Sign in") }
    if (!create) {
        TextButton(
            onClick = {
                scope.launch {
                    vm.cloud.sendPasswordReset(email)
                        .onSuccess { info = "Password reset email sent to $email" }
                        .onFailure { error = it.message }
                }
            },
            enabled = email.contains("@") && !s.busy,
        ) { Text("Forgot password?") }
    }
    Text(
        "Each person uses their own account. Your password is handled by Firebase and never stored by the app.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    DisconnectButton(vm)
}

@Composable
private fun HouseholdSection(vm: AppViewModel, s: SyncState) {
    val scope = rememberCoroutineScope()
    var houseName by rememberSaveable { mutableStateOf("Ghar Ledger") }
    var code by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Text("Phone 1 — create the household", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(houseName, { houseName = it.take(40) }, label = { Text("Household name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(
        onClick = {
            error = null
            scope.launch { vm.cloud.createHousehold(houseName).onFailure { error = it.message } }
        },
        enabled = !s.busy,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(18.dp),
    ) { Text("Create household") }

    HorizontalDivider()

    Text("Phone 2 — join with an invitation code", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        code, { code = it.uppercase().take(9) }, label = { Text("Invitation code, e.g. K7QM-3XRP") }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace, letterSpacing = 2.sp),
        modifier = Modifier.fillMaxWidth(),
    )
    FilledTonalButton(
        onClick = {
            error = null
            scope.launch { vm.cloud.joinHousehold(code).onFailure { error = it.message } }
        },
        enabled = !s.busy && code.count { it.isLetterOrDigit() } == 8,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(18.dp),
    ) { Text("Join household") }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    Text(
        "Entries already on this phone will be added to the shared ledger.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SignOutButton(vm)
}

@Composable
private fun ConnectedSection(vm: AppViewModel, s: SyncState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var invite by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilledTonalButton(onClick = { vm.cloud.syncNow() }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp)) {
            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Sync now")
        }
        FilledTonalButton(
            onClick = {
                error = null
                scope.launch { vm.cloud.createInvite().onSuccess { invite = it }.onFailure { error = it.message } }
            },
            enabled = !s.busy,
            modifier = Modifier.weight(1f).height(50.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Invite partner")
        }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    invite?.let { c ->
        InfoCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("Invitation code (valid 7 days)", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Text(c, fontFamily = FontFamily.Monospace, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { Share.copy(context, "Invitation code", c) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }
                    Button(onClick = {
                        Share.text(
                            context,
                            "🏠 Join our Ghar Ledger household!\n\n1. Install Ghar Ledger\n2. Open Settings → Cloud sync and set it up\n3. Create your account\n4. Tap “Join household” and enter this code:\n\n*$c*\n\n(Valid for 7 days)",
                            "Share invitation",
                        )
                    }) {
                        Icon(Icons.Rounded.ShareIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
    InfoCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Signed in as ${s.email}", style = MaterialTheme.typography.bodyMedium)
            Text("Household: ${s.householdName}", style = MaterialTheme.typography.bodyMedium)
            Text("Firebase project: ${s.projectId ?: "—"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Changes made offline are kept and uploaded automatically. If both phones edit the same entry, the most recent edit is kept.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    SignOutButton(vm)
}

@Composable
private fun SignOutButton(vm: AppViewModel) {
    var confirm by remember { mutableStateOf(false) }
    TextButton(onClick = { confirm = true }) {
        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Sign out")
    }
    if (confirm) {
        ConfirmDialog(
            title = "Sign out?",
            message = "Sync stops on this phone. Your entries stay on this phone and in the household.",
            confirmLabel = "Sign out",
            onConfirm = { confirm = false; vm.cloud.signOut() },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun DisconnectButton(vm: AppViewModel) {
    var confirm by remember { mutableStateOf(false) }
    TextButton(onClick = { confirm = true }) { Text("Turn off cloud sync on this phone") }
    if (confirm) {
        ConfirmDialog(
            title = "Turn off cloud sync?",
            message = "The Firebase settings are removed from this phone. All entries stay on this phone.",
            confirmLabel = "Turn off",
            onConfirm = { confirm = false; vm.cloud.disconnect() },
            onDismiss = { confirm = false },
        )
    }
}
