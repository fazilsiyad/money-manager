@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fazilsiyad.moneymanager.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fazilsiyad.moneymanager.data.AppData
import com.fazilsiyad.moneymanager.data.Categories
import com.fazilsiyad.moneymanager.data.Repository
import com.fazilsiyad.moneymanager.data.Txn
import com.fazilsiyad.moneymanager.data.TxnType
import com.fazilsiyad.moneymanager.util.Fmt
import java.time.LocalDate

/**
 * Full-screen form for adding or editing a transaction. For an expense it asks for the
 * amount, the purpose, a category from the drop-down list, the account and the date.
 */
@Composable
fun TxnEditorDialog(
    data: AppData,
    repo: Repository,
    existing: Txn?,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSwitchToFixed: (LocalDate) -> Unit = {}
) {
    val accounts = data.accounts
    val currency = data.settings.currency
    var type by remember { mutableStateOf(existing?.type ?: TxnType.EXPENSE) }
    var amountText by remember { mutableStateOf(existing?.let { Fmt.plain(it.amount) } ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: Categories.expenseNames.first()) }
    var accountId by remember { mutableStateOf(existing?.accountId ?: accounts.first().id) }
    var toAccountId by remember {
        mutableStateOf(existing?.toAccountId ?: accounts.getOrNull(1)?.id ?: accounts.first().id)
    }
    var date by remember { mutableStateOf(existing?.date ?: initialDate) }
    var split by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val categories = if (type == TxnType.INCOME) Categories.incomeNames else Categories.expenseNames
    LaunchedEffect(type) {
        if (type != TxnType.TRANSFER && category !in categories) category = categories.first()
    }

    fun save() {
        val amount = amountText.toDoubleOrNull()
        when {
            amount == null || amount <= 0.0 -> error = "Please enter the amount"
            type == TxnType.TRANSFER && accountId == toAccountId -> error = "Choose two different accounts"
            else -> {
                val finalCategory = if (type == TxnType.TRANSFER) "Transfer" else category
                val finalTo = if (type == TxnType.TRANSFER) toAccountId else null
                when {
                    existing != null -> repo.saveTxn(
                        existing.copy(
                            type = type,
                            amount = amount,
                            category = finalCategory,
                            note = note.trim(),
                            accountId = accountId,
                            toAccountId = finalTo,
                            date = date
                        )
                    )
                    type == TxnType.INCOME && split -> repo.addSplitIncome(amount, finalCategory, note.trim(), date)
                    else -> repo.addTxn(type, amount, finalCategory, note.trim(), accountId, finalTo, date)
                }
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                    Text(
                        if (existing == null) "Add transaction" else "Edit transaction",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (existing != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }

                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (existing == null) {
                        OutlinedButton(
                            onClick = { onSwitchToFixed(date) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("📅  Monthly EMI, rent or FD? Schedule it instead")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TxnType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t; error = null },
                                label = { Text(t.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { raw -> Fmt.cleanAmountInput(raw)?.let { amountText = it; error = null } },
                        label = { Text("How much?") },
                        prefix = { Text(currency) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineSmall,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = {
                            Text(
                                when (type) {
                                    TxnType.EXPENSE -> "What did you spend it on? (purpose)"
                                    TxnType.INCOME -> "Where did it come from?"
                                    TxnType.TRANSFER -> "Note (optional)"
                                }
                            )
                        },
                        placeholder = { if (type == TxnType.EXPENSE) Text("e.g. Lunch with team, petrol for bike") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (type != TxnType.TRANSFER) {
                        DropdownField(
                            label = "Category",
                            options = categories,
                            selected = category,
                            display = { "${Categories.emoji(it)}  $it" },
                            onSelect = { category = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Quick picks for the most common categories.
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            categories.take(8).forEach { c ->
                                FilterChip(
                                    selected = category == c,
                                    onClick = { category = c },
                                    label = { Text("${Categories.emoji(c)} $c") }
                                )
                            }
                        }
                    }

                    when {
                        type == TxnType.TRANSFER -> {
                            DropdownField(
                                label = "From account",
                                options = accounts,
                                selected = accounts.find { it.id == accountId } ?: accounts.first(),
                                display = { it.name },
                                onSelect = { accountId = it.id },
                                modifier = Modifier.fillMaxWidth()
                            )
                            DropdownField(
                                label = "To account",
                                options = accounts,
                                selected = accounts.find { it.id == toAccountId } ?: accounts.first(),
                                display = { it.name },
                                onSelect = { toAccountId = it.id },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        type == TxnType.INCOME && existing == null && split -> Unit
                        else -> DropdownField(
                            label = if (type == TxnType.INCOME) "Received in" else "Paid from",
                            options = accounts,
                            selected = accounts.find { it.id == accountId } ?: accounts.first(),
                            display = { "${it.name}  (${Fmt.money(data.balanceOf(it.id), currency)})" },
                            onSelect = { accountId = it.id },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (type == TxnType.INCOME && existing == null) {
                        val pcts = data.settings.splitPercents
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = split, onCheckedChange = { split = it })
                            Text(
                                "Split across my ${accounts.size} accounts (" +
                                    pcts.take(accounts.size).joinToString(" / ") { "$it%" } + ")"
                            )
                        }
                        val amount = amountText.toDoubleOrNull()
                        if (split && amount != null && amount > 0) {
                            accounts.forEachIndexed { i, a ->
                                val pct = pcts.getOrElse(i) { 0 }
                                Text(
                                    "• ${a.name}: ${Fmt.money(amount * pct / 100.0, currency)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "Change the split percentages in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DateField(label = "Date", date = date, onChange = { date = it }, modifier = Modifier.fillMaxWidth())

                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Spacer(Modifier.height(8.dp))
                }

                Button(
                    onClick = { save() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(52.dp)
                ) {
                    Text(if (existing == null) "Save" else "Save changes", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this transaction?") },
            text = {
                Text(
                    if (existing.fixedId != null) {
                        "This payment will be marked unpaid again on the calendar."
                    } else {
                        "This can't be undone."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    repo.deleteTxn(existing.id)
                    confirmDelete = false
                    onDismiss()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}
