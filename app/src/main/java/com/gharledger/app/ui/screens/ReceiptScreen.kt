package com.gharledger.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image as ImageIcon
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gharledger.app.data.TransactionDraft
import com.gharledger.app.domain.Dates
import com.gharledger.app.domain.Money
import com.gharledger.app.receipt.ParsedReceipt
import com.gharledger.app.receipt.ReceiptParsers
import com.gharledger.app.ui.AppViewModel
import com.gharledger.app.ui.components.BackTopBar
import com.gharledger.app.ui.components.InfoCard
import com.gharledger.app.ui.theme.LocalLedgerColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Editable copy of one receipt line. */
private class ItemRow(name: String, qty: String, price: String) {
    var name by mutableStateOf(name)
    var qty by mutableStateOf(qty)
    var price by mutableStateOf(price)
}

private fun moneyField(p: Long?): String = if (p == null || p == 0L) "" else Money.toInput(p)

@Composable
fun ReceiptScreen(vm: AppViewModel, onBack: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lc = LocalLedgerColors.current

    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var parsed by remember { mutableStateOf(false) }
    var categoryId by remember { mutableStateOf("foodpanda") }

    var merchant by remember { mutableStateOf("") }
    var epochDay by remember { mutableLongStateOf(Dates.today()) }
    val items = remember { mutableStateListOf<ItemRow>() }
    var subtotal by remember { mutableStateOf("") }
    var discount by remember { mutableStateOf("") }
    var delivery by remember { mutableStateOf("") }
    var other by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }

    fun fill(r: ParsedReceipt) {
        merchant = r.merchant
        r.dateEpochDay?.let { epochDay = it }
        items.clear()
        r.items.forEach { items.add(ItemRow(it.name, it.quantity.toString(), moneyField(it.pricePaisa))) }
        subtotal = moneyField(r.subtotalPaisa)
        discount = moneyField(r.discountPaisa)
        delivery = moneyField(r.deliveryPaisa)
        other = moneyField(r.otherChargesPaisa)
        total = moneyField(r.totalPaisa)
        confirmed = false
        parsed = true
    }

    fun process(uri: Uri) {
        busy = true
        error = null
        scope.launch {
            try {
                preview = withContext(Dispatchers.IO) { loadPreview(context, uri) }
                val rows = vm.readReceipt(uri)
                if (rows.isEmpty()) {
                    error = "No text found in this image. Try a clearer screenshot, or enter the details below."
                    fill(ParsedReceipt("manual", "", null, emptyList(), null, null, null, null, null))
                } else {
                    val parser = ReceiptParsers.pick(rows)
                    categoryId = parser.categoryId
                    fill(parser.parse(rows))
                }
            } catch (e: Exception) {
                error = "Could not read the image: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) process(uri)
    }

    val totalPaisa = Money.parseToPaisa(total)
    val itemsSum = items.sumOf { Money.parseToPaisa(it.price) ?: 0L }
    val computed = itemsSum - (Money.parseToPaisa(discount) ?: 0L) + (Money.parseToPaisa(delivery) ?: 0L) + (Money.parseToPaisa(other) ?: 0L)
    val mismatch = totalPaisa != null && items.isNotEmpty() && itemsSum > 0 && computed != totalPaisa

    Scaffold(topBar = { BackTopBar("Scan receipt", onBack) }) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Read on your phone only. The screenshot is never uploaded or stored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                onClick = { if (!busy) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(Modifier.heightIn(min = 140.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val bmp = preview
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Selected screenshot",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(24.dp)),
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(Icons.Rounded.ImageIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Choose a Foodpanda order screenshot", style = MaterialTheme.typography.titleSmall)
                            Text("Tap to open your photos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (busy) CircularProgressIndicator()
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            if (!parsed && !busy) {
                TextButton(onClick = { fill(ParsedReceipt("manual", "", null, emptyList(), null, null, null, null, null)) }) {
                    Text("Skip — enter order details by hand")
                }
            }

            if (parsed) {
                Text("Check and correct the details", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = merchant, onValueChange = { merchant = it.take(80) },
                    label = { Text("Restaurant / shop") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                )
                Surface(
                    onClick = { showDate = true },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Order date: " + Dates.day(epochDay), modifier = Modifier.weight(1f))
                        Text("Change", color = MaterialTheme.colorScheme.primary)
                    }
                }

                InfoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Items", style = MaterialTheme.typography.titleSmall)
                        if (items.isEmpty()) {
                            Text("No items detected. You can add them, or just enter the final total.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        items.forEachIndexed { index, row ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = row.qty, onValueChange = { v -> row.qty = v.filter { it.isDigit() }.take(2) },
                                    label = { Text("Qty") }, singleLine = true, modifier = Modifier.width(64.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                )
                                OutlinedTextField(
                                    value = row.name, onValueChange = { row.name = it.take(80) },
                                    label = { Text("Item") }, singleLine = true, modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = row.price, onValueChange = { v -> row.price = cleanMoney(v) },
                                    label = { Text("Rs") }, singleLine = true, modifier = Modifier.width(92.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                )
                                IconButton(onClick = { items.removeAt(index) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove item")
                                }
                            }
                        }
                        TextButton(onClick = { items.add(ItemRow("", "1", "")) }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Add item")
                        }
                    }
                }

                InfoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MoneyRow("Subtotal", subtotal) { subtotal = it }
                        MoneyRow("Discount / voucher", discount) { discount = it }
                        MoneyRow("Delivery fee", delivery) { delivery = it }
                        MoneyRow("Taxes & other charges", other) { other = it }
                        OutlinedTextField(
                            value = total, onValueChange = { total = cleanMoney(it) },
                            label = { Text("FINAL ORDER TOTAL (saved to ledger)") },
                            prefix = { Text("PKR ") }, singleLine = true,
                            isError = totalPaisa == null || totalPaisa <= 0L,
                            textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                        )
                    }
                }

                if (mismatch) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = lc.warning, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Items − discount + fees = ${Money.format(computed)}, which differs from the total. Please check against the screenshot.",
                            style = MaterialTheme.typography.bodySmall,
                            color = lc.warning,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = confirmed, onCheckedChange = { confirmed = it })
                    Text("I have checked these details against the screenshot", style = MaterialTheme.typography.bodyMedium)
                }

                Button(
                    onClick = {
                        val t = totalPaisa ?: return@Button
                        val detailsText = buildString {
                            items.filter { it.name.isNotBlank() }.forEach { r ->
                                append(r.qty.ifBlank { "1" }).append("× ").append(r.name.trim())
                                Money.parseToPaisa(r.price)?.let { append(" — ").append(Money.format(it)) }
                                append("\n")
                            }
                            Money.parseToPaisa(subtotal)?.let { append("Subtotal: ").append(Money.format(it)).append("\n") }
                            Money.parseToPaisa(discount)?.let { if (it > 0) append("Discount: −").append(Money.format(it)).append("\n") }
                            Money.parseToPaisa(delivery)?.let { if (it > 0) append("Delivery: ").append(Money.format(it)).append("\n") }
                            Money.parseToPaisa(other)?.let { if (it > 0) append("Taxes/charges: ").append(Money.format(it)).append("\n") }
                            append("Total: ").append(Money.format(t))
                        }
                        vm.save(
                            TransactionDraft(
                                categoryId = categoryId,
                                amountPaisa = t,
                                dateEpochDay = epochDay,
                                description = "Foodpanda order",
                                merchant = merchant,
                                details = detailsText,
                            ),
                            null,
                        ) { onSaved() }
                    },
                    enabled = confirmed && totalPaisa != null && totalPaisa > 0L,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(
                        if (totalPaisa != null && totalPaisa > 0) "Save ${Money.format(totalPaisa)} to ledger" else "Enter the final total",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                ) { Text("Choose a different screenshot") }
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
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun MoneyRow(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { onChange(cleanMoney(it)) },
        label = { Text(label) }, prefix = { Text("PKR ") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
    )
}

private fun cleanMoney(v: String): String = v.filter { it.isDigit() || it == '.' || it == ',' }.take(14)

/** Downscaled preview kept in memory only. */
private fun loadPreview(context: android.content.Context, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outHeight / sample > 1400 || bounds.outWidth / sample > 1400) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}
