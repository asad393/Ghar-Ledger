package com.gharledger.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share as ShareIcon
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gharledger.app.domain.BalanceStatus
import com.gharledger.app.domain.Dates
import com.gharledger.app.domain.LedgerCalculator
import com.gharledger.app.domain.Money
import com.gharledger.app.domain.SummaryBuilder
import com.gharledger.app.domain.SummaryOptions
import com.gharledger.app.ui.AppViewModel
import com.gharledger.app.ui.components.EmptyState
import com.gharledger.app.ui.components.LoadingState
import com.gharledger.app.ui.components.SectionHeader
import com.gharledger.app.ui.components.SyncChip
import com.gharledger.app.ui.components.TransactionRow
import com.gharledger.app.ui.theme.LocalLedgerColors
import com.gharledger.app.ui.theme.MoneyStyle
import com.gharledger.app.util.Share
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onAddExpense: () -> Unit,
    onAddPayment: () -> Unit,
    onScanReceipt: () -> Unit,
    onOpen: (String) -> Unit,
    onSeeAll: () -> Unit,
    onOpenSync: () -> Unit,
) {
    val txs by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val sync by vm.syncState.collectAsState()
    val pending by vm.pendingCount.collectAsState()
    val name by vm.displayName.collectAsState()
    val context = LocalContext.current

    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { inner ->
        val list = txs
        if (list == null) {
            Box(Modifier.padding(inner)) { LoadingState() }
        } else {
            val month = remember { YearMonth.now() }
            val all = remember(list) { LedgerCalculator.totals(list) }
            val monthTotals = remember(list) {
                LedgerCalculator.totals(list, Dates.monthStart(month), Dates.monthEnd(month))
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            ) {
                item {
                    Header(name = name, syncChip = { SyncChip(sync, pending, onOpenSync) })
                    Spacer(Modifier.height(18.dp))
                }
                item {
                    BalanceHero(balancePaisa = all.balancePaisa)
                    Spacer(Modifier.height(14.dp))
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(
                            label = "Expenses · ${month.month.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            value = Money.format(monthTotals.expensesPaisa),
                            icon = Icons.Rounded.TrendingUp,
                            tint = LocalLedgerColors.current.expense,
                            modifier = Modifier.weight(1f),
                        )
                        StatCard(
                            label = "Payments received",
                            value = Money.format(monthTotals.paymentsPaisa),
                            icon = Icons.Rounded.TrendingDown,
                            tint = LocalLedgerColors.current.payment,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                }
                item {
                    Button(
                        onClick = onAddExpense,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Expense", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = onAddPayment,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Record payment", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onScanReceipt,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan receipt", maxLines = 1)
                        }
                    }
                }
                item {
                    SectionHeader("Recent transactions", if (list.isNotEmpty()) "See all" else null, onSeeAll)
                }
                if (list.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No entries yet",
                            message = "Tap “Add Expense” to record your first household expense.",
                        )
                    }
                } else {
                    items(list.take(6), key = { it.id }) { tx ->
                        TransactionRow(tx, onClick = { onOpen(tx.id) }, showPending = sync.active)
                    }
                }
                item {
                    Spacer(Modifier.height(18.dp))
                    OutlinedButton(
                        onClick = {
                            val order = categories.associate { it.id to it.sortOrder }
                            val text = SummaryBuilder.build(
                                list,
                                SummaryOptions(
                                    periodLabel = Dates.month(month),
                                    fromEpochDay = Dates.monthStart(month),
                                    toEpochDay = Dates.monthEnd(month),
                                    isMonthly = true,
                                    categoryOrder = order,
                                ),
                            )
                            Share.text(context, text)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalLedgerColors.current.whatsapp),
                    ) {
                        Icon(Icons.Rounded.ShareIcon, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share WhatsApp Summary", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(name: String, syncChip: @Composable () -> Unit) {
    val hour = remember { LocalTime.now().hour }
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                "GHAR LEDGER",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 2.sp,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                if (name.isNotBlank()) "$greeting, $name" else greeting,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                Dates.day(LocalDate.now().toEpochDay()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        syncChip()
    }
}

@Composable
private fun BalanceHero(balancePaisa: Long) {
    val lc = LocalLedgerColors.current
    val status = LedgerCalculator.status(balancePaisa)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(lc.heroStart, lc.heroEnd)))
            .padding(22.dp),
    ) {
        // decorative soft circle
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(120.dp)
                .padding(start = 40.dp, bottom = 40.dp)
                .clip(RoundedCornerShape(60.dp))
                .background(Color.White.copy(alpha = 0.06f)),
        )
        Column {
            Text(
                when (status) {
                    BalanceStatus.ADVANCE -> "Advance / credit"
                    else -> "Outstanding balance"
                },
                color = lc.onHero.copy(alpha = 0.85f),
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                Money.format(if (balancePaisa < 0) -balancePaisa else balancePaisa),
                color = lc.onHero,
                style = MoneyStyle,
                maxLines = 1,
            )
            Spacer(Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.16f)) {
                Text(
                    when (status) {
                        BalanceStatus.OWED -> "Still to be paid to the household"
                        BalanceStatus.ADVANCE -> "Paid in advance — nothing owed"
                        BalanceStatus.SETTLED -> "All settled ✓"
                    },
                    color = lc.onHero,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(Modifier.padding(16.dp)) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
