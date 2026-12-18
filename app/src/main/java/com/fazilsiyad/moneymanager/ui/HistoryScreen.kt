@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fazilsiyad.moneymanager.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fazilsiyad.moneymanager.data.AppData
import com.fazilsiyad.moneymanager.data.Txn
import com.fazilsiyad.moneymanager.data.TxnType
import com.fazilsiyad.moneymanager.util.Fmt
import java.time.YearMonth

@Composable
fun HistoryScreen(data: AppData, onEdit: (Txn) -> Unit) {
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf<TxnType?>(null) }
    var allTime by rememberSaveable { mutableStateOf(false) }
    val currency = data.settings.currency

    val list = remember(data, month, query, typeFilter, allTime) {
        val q = query.trim()
        data.txns
            .filter { allTime || YearMonth.from(it.date) == month }
            .filter { typeFilter == null || it.type == typeFilter }
            .filter {
                q.isEmpty() ||
                    it.note.contains(q, ignoreCase = true) ||
                    it.category.contains(q, ignoreCase = true) ||
                    data.accountName(it.accountId).contains(q, ignoreCase = true)
            }
            .sortedWith(compareByDescending<Txn> { it.date }.thenByDescending { it.id })
    }
    val grouped = list.groupBy { it.date }
    val spent = list.filter { it.type == TxnType.EXPENSE }.sumOf { it.amount }
    val received = list.filter { it.type == TxnType.INCOME }.sumOf { it.amount }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 12.dp)) {
            if (!allTime) MonthSwitcher(month = month, onChange = { month = it })
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search purpose, category or account") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear") }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = typeFilter == null, onClick = { typeFilter = null }, label = { Text("All") })
                TxnType.entries.forEach { t ->
                    FilterChip(selected = typeFilter == t, onClick = { typeFilter = t }, label = { Text(t.label) })
                }
                FilterChip(selected = allTime, onClick = { allTime = !allTime }, label = { Text("All time") })
            }
            Text(
                "Spent ${Fmt.money(spent, currency)} · Received ${Fmt.money(received, currency)} · ${list.size} entries",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (list.isEmpty()) {
                item {
                    Text(
                        "No transactions here yet. Tap the + button to add one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            grouped.forEach { (date, txns) ->
                item(key = "header-$date") {
                    val daySpent = txns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amount }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            date.format(Fmt.dayWithWeek),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (daySpent > 0) {
                            Text(
                                "-" + Fmt.money(daySpent, currency),
                                style = MaterialTheme.typography.labelLarge,
                                color = AppColors.Expense
                            )
                        }
                    }
                }
                items(txns, key = { it.id }) { t -> TxnRow(t, data) { onEdit(t) } }
            }
        }
    }
}
