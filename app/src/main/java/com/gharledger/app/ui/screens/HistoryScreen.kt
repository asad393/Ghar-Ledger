package com.gharledger.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gharledger.app.domain.Dates
import com.gharledger.app.domain.LedgerCalculator
import com.gharledger.app.domain.Money
import com.gharledger.app.ui.AppViewModel
import com.gharledger.app.ui.components.EmptyState
import com.gharledger.app.ui.components.LoadingState
import com.gharledger.app.ui.components.SimpleTopBar
import com.gharledger.app.ui.components.TransactionRow
import java.time.YearMonth

@Composable
fun HistoryScreen(vm: AppViewModel, onOpen: (String) -> Unit) {
    val txs by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val sync by vm.syncState.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) } // "" = all time
    var categoryId by rememberSaveable { mutableStateOf("") } // "" = all
    val month: YearMonth? = if (monthText.isBlank()) null else YearMonth.parse(monthText)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { SimpleTopBar("History") },
    ) { inner ->
        val list = txs
        if (list == null) {
            Box(Modifier.padding(inner)) { LoadingState() }
        } else {
            HistoryList(list, categories, sync.active, query, { query = it }, month, { monthText = it }, categoryId, { categoryId = it }, inner, onOpen)
        }
    }
}

@Composable
private fun HistoryList(
    list: List<com.gharledger.app.data.TransactionEntity>,
    categories: List<com.gharledger.app.data.CategoryEntity>,
    syncActive: Boolean,
    query: String,
    setQuery: (String) -> Unit,
    month: YearMonth?,
    setMonthText: (String) -> Unit,
    categoryId: String,
    setCategoryId: (String) -> Unit,
    inner: androidx.compose.foundation.layout.PaddingValues,
    onOpen: (String) -> Unit,
) {
        val filtered = remember(list, query, month, categoryId) {
            val q = query.trim().lowercase()
            list.filter { t ->
                (month == null || (t.dateEpochDay >= Dates.monthStart(month) && t.dateEpochDay <= Dates.monthEnd(month))) &&
                    (categoryId.isBlank() || t.categoryId == categoryId) &&
                    (q.isEmpty() || t.categoryName.lowercase().contains(q) || t.description.lowercase().contains(q) ||
                        t.merchant.lowercase().contains(q) || t.details.lowercase().contains(q) ||
                        Money.format(t.amountPaisa).contains(q) || Money.toInput(t.amountPaisa).contains(q))
            }
        }
        val totals = remember(filtered) { LedgerCalculator.totals(filtered) }
        val grouped = remember(filtered) { filtered.groupBy { it.dateEpochDay } }

        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = setQuery,
                    placeholder = { Text("Search notes, shops, amounts…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { setQuery("") }) { Icon(Icons.Rounded.Close, contentDescription = "Clear search") }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        setMonthText((month ?: YearMonth.now()).minusMonths(1).toString())
                    }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month") }
                    Text(
                        month?.let { Dates.month(it) } ?: "All time",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        setMonthText((month ?: YearMonth.now()).plusMonths(1).toString())
                    }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month") }
                    TextButton(onClick = { setMonthText(if (month == null) YearMonth.now().toString() else "") }) {
                        Text(if (month == null) "This month" else "All time")
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                    item {
                        FilterChip(selected = categoryId.isBlank(), onClick = { setCategoryId("") }, label = { Text("All") })
                    }
                    items(categories, key = { it.id }) { c ->
                        FilterChip(
                            selected = categoryId == c.id,
                            onClick = { setCategoryId(if (categoryId == c.id) "" else c.id) },
                            label = { Text(c.name) },
                        )
                    }
                }
            }
            item {
                Column(Modifier.padding(vertical = 8.dp, horizontal = 4.dp)) {
                    Text(
                        "${filtered.size} entries · Expenses ${Money.format(totals.expensesPaisa)} · Payments ${Money.format(totals.paymentsPaisa)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.SearchOff,
                        title = "Nothing here",
                        message = if (list.isEmpty()) "Your entries will appear here." else "No entries match these filters.",
                    )
                }
            } else {
                grouped.forEach { (day, dayItems) ->
                    item(key = "h$day") {
                        Text(
                            Dates.header(day),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 2.dp),
                        )
                    }
                    items(dayItems, key = { it.id }) { tx ->
                        TransactionRow(tx, onClick = { onOpen(tx.id) }, showPending = syncActive)
                    }
                }
            }
        }
}
