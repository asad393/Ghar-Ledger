package com.gharledger.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gharledger.app.data.TransactionDraft
import com.gharledger.app.data.TxType
import com.gharledger.app.domain.Dates
import com.gharledger.app.domain.DefaultCategories
import com.gharledger.app.domain.Money
import com.gharledger.app.ui.AppViewModel
import com.gharledger.app.ui.components.BackTopBar
import com.gharledger.app.ui.components.CategoryBadge
import com.gharledger.app.ui.components.ConfirmDialog

@Composable
fun EntryScreen(
    vm: AppViewModel,
    editId: String?,
    initialType: String,
    onBack: () -> Unit,
    onScanReceipt: () -> Unit,
) {
    val categories by vm.categories.collectAsState()
    var loaded by rememberSaveable { mutableStateOf(editId == null) }
    var type by rememberSaveable { mutableStateOf(initialType) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable {
        mutableStateOf(if (initialType == TxType.PAYMENT) DefaultCategories.PAYMENT_RECEIVED else "")
    }
    var epochDay by rememberSaveable { mutableLongStateOf(Dates.today()) }
    var description by rememberSaveable { mutableStateOf("") }
    var merchant by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf("") }
    var showDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var triedSave by remember { mutableStateOf(false) }

    LaunchedEffect(editId) {
        if (editId != null && !loaded) {
            val t = vm.getTransaction(editId)
            if (t != null) {
                type = t.type
                amountText = Money.toInput(t.amountPaisa)
                categoryId = t.categoryId
                epochDay = t.dateEpochDay
                description = t.description
                merchant = t.merchant
                details = t.details
            }
            loaded = true
        }
    }

    val amount = Money.parseToPaisa(amountText)
    val amountError = triedSave && (amount == null || amount <= 0L)
    val visibleCats = categories.filter { it.type == type }
    val categoryError = triedSave && visibleCats.none { it.id == categoryId }

    Scaffold(
        topBar = {
            BackTopBar(
                title = if (editId == null) (if (type == TxType.PAYMENT) "Record payment" else "Add expense") else "Edit entry",
                onBack = onBack,
                actions = {
                    if (editId != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete entry")
                        }
                    }
                },
            )
        },
    ) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val options = listOf(TxType.EXPENSE to "Expense", TxType.PAYMENT to "Payment received")
                options.forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = type == value,
                        onClick = {
                            if (type != value) {
                                type = value
                                categoryId = if (value == TxType.PAYMENT) DefaultCategories.PAYMENT_RECEIVED else ""
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    ) { Text(label, maxLines = 1) }
                }
            }

            if (type == TxType.PAYMENT) {
                Text(
                    "Money given to settle household expenses (cash or bank transfer). This reduces the outstanding balance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { v -> amountText = v.filter { it.isDigit() || it == '.' || it == ',' }.take(16) },
                label = { Text("Amount") },
                prefix = { Text("PKR ") },
                singleLine = true,
                isError = amountError,
                supportingText = {
                    when {
                        amountError -> Text("Enter an amount greater than zero (up to 2 decimals)")
                        amount != null && amount > 0 -> Text(Money.format(amount))
                    }
                },
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
            )

            Column {
                Text("Category", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    visibleCats.forEach { c ->
                        val selected = c.id == categoryId
                        Surface(
                            onClick = { categoryId = c.id },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CategoryBadge(c.iconKey, size = 30.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(c.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (categoryError) {
                    Spacer(Modifier.height(6.dp))
                    Text("Please choose a category", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            if (type == TxType.EXPENSE && editId == null) {
                OutlinedButton(onClick = onScanReceipt, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Fill from a Foodpanda screenshot")
                }
            }

            Surface(
                onClick = { showDate = true },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Date", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Dates.day(epochDay), style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Change", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(300) },
                label = { Text("Note (optional)") },
                placeholder = { Text(if (type == TxType.PAYMENT) "e.g. Bank transfer" else "e.g. December bill") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )

            if (type == TxType.EXPENSE) {
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it.take(80) },
                    label = { Text("Shop / restaurant (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                )
            }

            if (details.isNotBlank()) {
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(2000) },
                    label = { Text("Order details") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    minLines = 2,
                )
            }

            Button(
                onClick = {
                    triedSave = true
                    val a = amount
                    if (a != null && a > 0 && visibleCats.any { it.id == categoryId }) {
                        vm.save(
                            TransactionDraft(
                                categoryId = categoryId,
                                amountPaisa = a,
                                dateEpochDay = epochDay,
                                description = description,
                                merchant = if (type == TxType.EXPENSE) merchant else "",
                                details = details,
                            ),
                            editId,
                        ) { onBack() }
                    }
                },
                enabled = loaded,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(20.dp),
            ) {
                Text(if (editId == null) "Save" else "Save changes", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = Dates.epochDayToUtcMillis(epochDay))
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { epochDay = Dates.utcMillisToEpochDay(it) }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }

    if (confirmDelete && editId != null) {
        ConfirmDialog(
            title = "Delete this entry?",
            message = "The balance will be recalculated. If cloud sync is on, it will also be removed from the other phone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                vm.delete(editId) { onBack() }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
