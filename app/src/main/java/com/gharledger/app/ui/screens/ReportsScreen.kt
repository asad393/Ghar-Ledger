package com.gharledger.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Share as ShareIcon
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gharledger.app.data.TransactionEntity
import com.gharledger.app.data.TxType
import com.gharledger.app.domain.BalanceStatus
import com.gharledger.app.domain.Dates
import com.gharledger.app.domain.LedgerCalculator
import com.gharledger.app.domain.Money
import com.gharledger.app.domain.SummaryBuilder
import com.gharledger.app.domain.SummaryOptions
import com.gharledger.app.ui.AppViewModel
import com.gharledger.app.ui.components.CategoryBadge
import com.gharledger.app.ui.components.InfoCard
import com.gharledger.app.ui.components.LoadingState
import com.gharledger.app.ui.components.SimpleTopBar
import com.gharledger.app.ui.theme.LocalLedgerColors
import com.gharledger.app.util.Share
import java.time.YearMonth

private enum class Period { THIS_MONTH, LAST_MONTH, CUSTOM }

@Composable
fun ReportsScreen(vm: AppViewModel) {
    val txs by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    var period by rememberSaveable { mutableStateOf(Period.THIS_MONTH) }
    var customFrom by rememberSaveable { mutableLongStateOf(Dates.monthStart(YearMonth.now())) }
    var customTo by rememberSaveable { mutableLongStateOf(Dates.today()) }
    var includeList by rememberSaveable { mutableStateOf(false) }
    var showRange by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { SimpleTopBar("Reports") },
    ) { inner ->
        val list = txs
        if (list == null) {
            Box(Modifier.padding(inner)) { LoadingState() }
        } else {
            val now = YearMonth.now()
            val (from, to, label, monthly) = when (period) {
                Period.THIS_MONTH -> Quad(Dates.monthStart(now), Dates.monthEnd(now), Dates.month(now), true)
                Period.LAST_MONTH -> now.minusMonths(1).let { Quad(Dates.monthStart(it), Dates.monthEnd(it), Dates.month(it), true) }
                Period.CUSTOM -> Quad(customFrom, customTo, "${Dates.day(customFrom)} – ${Dates.day(customTo)}", false)
            }
            ReportBody(
                list = list,
                order = categories.associate { it.id to it.sortOrder },
                from = from, to = to, label = label, monthly = monthly,
                period = period,
                onPeriod = { p -> period = p; if (p == Period.CUSTOM) showRange = true },
                onEditRange = { showRange = true },
                includeList = includeList,
                onIncludeList = { includeList = it },
                vm = vm,
                modifier = Modifier.padding(inner),
            )
        }
    }

    if (showRange) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = Dates.epochDayToUtcMillis(customFrom),
            initialSelectedEndDateMillis = Dates.epochDayToUtcMillis(customTo),
        )
        DatePickerDialog(
            onDismissRequest = { showRange = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = state.selectedStartDateMillis
                        val e = state.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            customFrom = Dates.utcMillisToEpochDay(s)
                            customTo = Dates.utcMillisToEpochDay(e)
                        }
                        showRange = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showRange = false }) { Text("Cancel") } },
        ) {
            DateRangePicker(state = state, modifier = Modifier.weight(1f))
        }
    }
}

private data class Quad(val from: Long, val to: Long, val label: String, val monthly: Boolean)

@Composable
private fun ReportBody(
    list: List<TransactionEntity>,
    order: Map<String, Int>,
    from: Long,
    to: Long,
    label: String,
    monthly: Boolean,
    period: Period,
    onPeriod: (Period) -> Unit,
    onEditRange: () -> Unit,
    includeList: Boolean,
    onIncludeList: (Boolean) -> Unit,
    vm: AppViewModel,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val lc = LocalLedgerColors.current
    val totals = remember(list, from, to) { LedgerCalculator.totals(list, from, to) }
    val bf = remember(list, from) { LedgerCalculator.broughtForward(list, from) }
    val closing = bf + totals.balancePaisa
    val cats = remember(list, from, to) {
        LedgerCalculator.categoryTotals(list, from, to).sortedWith(compareBy({ order[it.categoryId] ?: Int.MAX_VALUE }, { it.categoryName }))
    }
    val periodList = remember(list, from, to) { list.filter { it.dateEpochDay in from..to } }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.exportCsv(uri, periodList)
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val opts = listOf(Period.THIS_MONTH to "This month", Period.LAST_MONTH to "Last month", Period.CUSTOM to "Custom")
            opts.forEachIndexed { i, (p, l) ->
                SegmentedButton(
                    selected = period == p,
                    onClick = { onPeriod(p) },
                    shape = SegmentedButtonDefaults.itemShape(i, opts.size),
                ) { Text(l, maxLines = 1) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (period == Period.CUSTOM) TextButton(onClick = onEditRange) { Text("Change dates") }
        }

        InfoCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryLine("Total expenses", Money.format(totals.expensesPaisa), lc.expense)
                SummaryLine("Payments received", Money.format(totals.paymentsPaisa), lc.payment)
                if (bf != 0L) {
                    SummaryLine(
                        if (bf > 0) "Brought forward" else "Advance brought forward",
                        Money.format(if (bf < 0) -bf else bf),
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
                val status = LedgerCalculator.status(closing)
                SummaryLine(
                    when (status) {
                        BalanceStatus.ADVANCE -> "Advance / credit at end"
                        else -> "Outstanding at end of period"
                    },
                    Money.format(if (closing < 0) -closing else closing),
                    MaterialTheme.colorScheme.primary,
                    big = true,
                )
                Text(
                    "${totals.count} transactions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text("By category", style = MaterialTheme.typography.titleMedium)
        if (cats.isEmpty()) {
            Text("No entries in this period.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            InfoCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val maxExpense = cats.filter { it.type == TxType.EXPENSE }.maxOfOrNull { it.totalPaisa } ?: 1L
                    cats.forEach { c ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryBadge(c.iconKey, size = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row {
                                    Text(c.categoryName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                                    Text(
                                        (if (c.type == TxType.PAYMENT) "− " else "") + Money.format(c.totalPaisa),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (c.type == TxType.PAYMENT) lc.payment else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                if (c.type == TxType.EXPENSE) {
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (c.totalPaisa.toDouble() / maxExpense.toDouble()).toFloat().coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(6.dp),
                                    )
                                }
                                Text(
                                    "${c.count} entr${if (c.count == 1) "y" else "ies"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Include each transaction", style = MaterialTheme.typography.bodyLarge)
                Text("Adds a line per entry to the WhatsApp message", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = includeList, onCheckedChange = onIncludeList)
        }

        Button(
            onClick = {
                val text = SummaryBuilder.build(
                    list,
                    SummaryOptions(label, from, to, monthly, includeList, order),
                )
                Share.text(context, text)
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = lc.whatsapp),
        ) {
            Icon(Icons.Rounded.ShareIcon, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Share WhatsApp Summary", fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
            onClick = { csvLauncher.launch("ghar-ledger-${Dates.fileStamp()}.csv") },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(20.dp),
        ) {
            Icon(Icons.Rounded.FileDownload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Export this period as CSV")
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SummaryLine(label: String, value: String, color: androidx.compose.ui.graphics.Color, big: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = if (big) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            value,
            style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}
