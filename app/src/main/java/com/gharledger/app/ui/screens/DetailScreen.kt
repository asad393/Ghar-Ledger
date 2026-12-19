package com.gharledger.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gharledger.app.data.SyncStatus
import com.gharledger.app.data.TransactionEntity
import com.gharledger.app.data.TxType
import com.gharledger.app.domain.Dates
import com.gharledger.app.domain.Money
import com.gharledger.app.ui.AppViewModel
import com.gharledger.app.ui.components.BackTopBar
import com.gharledger.app.ui.components.CategoryBadge
import com.gharledger.app.ui.components.ConfirmDialog
import com.gharledger.app.ui.components.InfoCard
import com.gharledger.app.ui.components.LoadingState
import com.gharledger.app.ui.theme.LocalLedgerColors
import com.gharledger.app.ui.theme.MoneyStyle

@Composable
fun DetailScreen(vm: AppViewModel, id: String, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val flow = remember(id) { vm.observeTransaction(id) }
    val tx by flow.collectAsState(initial = null)
    val sync by vm.syncState.collectAsState()
    var loadedOnce by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(false) }

    LaunchedEffect(tx) {
        val t = tx
        if (t != null && !t.deleted) loadedOnce = true
        if (!left && ((t != null && t.deleted) || (loadedOnce && t == null))) {
            left = true
            onBack()
        }
    }

    Scaffold(topBar = { BackTopBar("Entry details", onBack) }) { inner ->
        val t = tx
        if (t == null || t.deleted) {
            Column(Modifier.padding(inner)) { LoadingState() }
        } else {
            DetailBody(t, sync.active, Modifier.padding(inner), onEdit = { onEdit(t.type) }, onDelete = { confirmDelete = true })
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this entry?",
            message = "The balance will be recalculated. If cloud sync is on, it will also be removed from the other phone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                vm.delete(id) { }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun DetailBody(t: TransactionEntity, syncOn: Boolean, modifier: Modifier, onEdit: () -> Unit, onDelete: () -> Unit) {
    val lc = LocalLedgerColors.current
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            CategoryBadge(t.categoryIcon, size = 64.dp)
            Spacer(Modifier.height(12.dp))
            Text(t.categoryName, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                (if (t.type == TxType.PAYMENT) "− " else "") + Money.format(t.amountPaisa),
                style = MoneyStyle,
                color = if (t.type == TxType.PAYMENT) lc.payment else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (t.type == TxType.PAYMENT) "Payment received · reduces balance" else "Household expense · adds to balance",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfoCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("Date", Dates.day(t.dateEpochDay))
                if (t.merchant.isNotBlank()) Field("Shop / restaurant", t.merchant)
                if (t.description.isNotBlank()) Field("Note", t.description)
                if (t.details.isNotBlank()) Field("Order details", t.details)
                HorizontalDivider()
                Field("Added by", t.createdByName.ifBlank { "This phone" })
                Field("Created", Dates.dateTime(t.createdAt))
                if (t.updatedAt != t.createdAt) Field("Last changed", Dates.dateTime(t.updatedAt))
                Field(
                    "Sync",
                    when {
                        !syncOn -> "Saved on this phone"
                        t.syncStatus == SyncStatus.SYNCED -> "Synced to household ✓"
                        else -> "Waiting to sync"
                    },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(18.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Delete")
            }
            Button(onClick = onEdit, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(18.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Edit")
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}
