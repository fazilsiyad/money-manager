@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fazilsiyad.moneymanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fazilsiyad.moneymanager.data.AppData
import com.fazilsiyad.moneymanager.data.FixedKind
import com.fazilsiyad.moneymanager.data.FixedPayment
import com.fazilsiyad.moneymanager.data.Repository
import com.fazilsiyad.moneymanager.util.Fmt
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun FixedScreen(data: AppData, repo: Repository, onEdit: (FixedPayment?) -> Unit) {
    val currency = data.settings.currency
    val thisMonth = YearMonth.now()
    val today = LocalDate.now()
    val running = data.fixed.filter { it.appliesTo(thisMonth) }
    val monthlyOut = running.filter { !it.kind.isSaving }.sumOf { it.amount }
    val monthlySaving = running.filter { it.kind.isSaving }.sumOf { it.amount }
    val loanOutstanding = data.fixed
        .filter { it.kind == FixedKind.LOAN_EMI && it.active && it.totalInstallments > 0 }
        .sumOf { it.amount * it.remainingInstallments }
    val savedInDeposits = data.fixed.filter { it.kind.isSaving }.sumOf { it.amount * it.paidCount }
    val sorted = data.fixed.sortedWith(compareBy<FixedPayment>({ !it.active }, { it.dayOfMonth }, { it.name }))

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionCard(title = "Every month") {
                Row(Modifier.fillMaxWidth()) {
                    StatTile("EMIs, rent & bills", Fmt.money(monthlyOut, currency), AppColors.Expense, Modifier.weight(1f))
                    StatTile("Deposits & savings", Fmt.money(monthlySaving, currency), AppColors.Saving, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    StatTile("Loan left to repay", Fmt.money(loanOutstanding, currency), AppColors.Upcoming, Modifier.weight(1f))
                    StatTile("Saved in deposits", Fmt.money(savedInDeposits, currency), AppColors.Paid, Modifier.weight(1f))
                }
            }
        }
        item {
            Button(onClick = { onEdit(null) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add EMI, rent, FD or bill")
            }
        }
        if (sorted.isEmpty()) {
            item {
                Text(
                    "Add your loans, rent and fixed deposits here. Give each one a name " +
                        "(like \"SBI Home Loan\") and the date it's debited every month; " +
                        "they'll show up on the calendar and you'll get a reminder before each one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
        items(sorted, key = { it.id }) { f ->
            FixedCard(
                f = f,
                data = data,
                today = today,
                onEdit = { onEdit(f) },
                onToggle = { ym -> repo.setPaid(f.id, ym, !f.isPaid(ym)) }
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun FixedCard(
    f: FixedPayment,
    data: AppData,
    today: LocalDate,
    onEdit: () -> Unit,
    onToggle: (YearMonth) -> Unit
) {
    val currency = data.settings.currency
    val thisMonth = YearMonth.from(today)
    SectionCard(title = null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(f.kind.emoji)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(f.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(f.kind.label, f.lender).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(Fmt.money(f.amount, currency), fontWeight = FontWeight.Bold)
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Debited on the ${Fmt.ordinal(f.dayOfMonth)} of every month from ${data.accountName(f.accountId)}",
            style = MaterialTheme.typography.bodySmall
        )
        if (f.totalInstallments > 0) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (f.paidCount.toFloat() / f.totalInstallments).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (f.kind.isSaving) AppColors.Saving else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            val remainingWord = if (f.kind.isSaving) "still to deposit" else "left to pay"
            Text(
                "${f.paidCount} of ${f.totalInstallments} paid · " +
                    "${Fmt.money(f.amount * f.remainingInstallments, currency)} $remainingWord · " +
                    "ends ${f.endMonth?.format(Fmt.monthShort) ?: "-"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
        when {
            !f.active -> Text("Paused", color = MaterialTheme.colorScheme.onSurfaceVariant)
            f.appliesTo(thisMonth) -> {
                val due = f.dueDate(thisMonth)
                val paid = f.isPaid(thisMonth)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (paid) "This month (${due.format(Fmt.shortDay)}): paid" else "This month: ${Fmt.dueLabel(due, today)} (${due.format(Fmt.shortDay)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            paid -> AppColors.Paid
                            due.isBefore(today) -> AppColors.Overdue
                            else -> AppColors.Upcoming
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (paid) {
                        OutlinedButton(onClick = { onToggle(thisMonth) }) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AppColors.Paid, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Paid")
                        }
                    } else {
                        FilledTonalButton(onClick = { onToggle(thisMonth) }) { Text("Mark paid") }
                    }
                }
            }
            thisMonth.isBefore(f.startMonth) -> Text(
                "Starts ${f.startMonth.format(Fmt.monthShort)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> Text("Completed 🎉", color = AppColors.Paid, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Form for adding or editing a loan EMI, rent, FD/RD or other fixed payment. */
@Composable
fun FixedEditorDialog(
    data: AppData,
    repo: Repository,
    existing: FixedPayment?,
    initialDate: LocalDate? = null,
    onDismiss: () -> Unit
) {
    val accounts = data.accounts
    val currency = data.settings.currency
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var kind by remember { mutableStateOf(existing?.kind ?: FixedKind.LOAN_EMI) }
    var lender by remember { mutableStateOf(existing?.lender ?: "") }
    var amountText by remember { mutableStateOf(existing?.let { Fmt.plain(it.amount) } ?: "") }
    var startDate by remember {
        mutableStateOf(
            existing?.let { it.dueDate(it.startMonth) } ?: initialDate ?: LocalDate.now()
        )
    }
    var debitDay by remember { mutableStateOf(existing?.dayOfMonth ?: (initialDate ?: LocalDate.now()).dayOfMonth) }
    var totalText by remember {
        mutableStateOf(existing?.totalInstallments?.takeIf { it > 0 }?.toString() ?: "")
    }
    var alreadyPaidText by remember { mutableStateOf("") }
    var accountId by remember { mutableStateOf(existing?.accountId ?: accounts.first().id) }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val namePlaceholder = when (kind) {
        FixedKind.LOAN_EMI -> "e.g. SBI Home Loan, HDFC Car Loan"
        FixedKind.RENT -> "e.g. Flat rent"
        FixedKind.FIXED_DEPOSIT -> "e.g. Post Office RD"
        FixedKind.SIP -> "e.g. Index fund SIP"
        FixedKind.INSURANCE -> "e.g. LIC policy"
        FixedKind.SUBSCRIPTION -> "e.g. Netflix"
        FixedKind.UTILITY -> "e.g. Electricity bill"
        FixedKind.OTHER -> "e.g. School fees"
    }
    val lenderLabel = when (kind) {
        FixedKind.LOAN_EMI -> "Bank / lender"
        FixedKind.RENT -> "Landlord"
        FixedKind.FIXED_DEPOSIT, FixedKind.SIP -> "Bank / fund"
        else -> "Paid to"
    }
    val digitsOnly: (String) -> Boolean = { s -> s.length <= 3 && s.all { it.isDigit() } }

    fun save() {
        val amount = amountText.toDoubleOrNull()
        val total = totalText.toIntOrNull() ?: 0
        val alreadyPaid = alreadyPaidText.toIntOrNull() ?: 0
        when {
            name.isBlank() -> error = "Give it a name, like \"SBI Home Loan\""
            amount == null || amount <= 0.0 -> error = "Enter the monthly amount"
            total > 0 && alreadyPaid > total -> error = "Paid installments can't be more than the total"
            else -> {
                val start = YearMonth.from(startDate)
                val paidMonths = existing?.paidMonths
                    ?: (0 until alreadyPaid).map { start.plusMonths(it.toLong()).toString() }.toSet()
                repo.saveFixed(
                    FixedPayment(
                        id = existing?.id ?: 0L,
                        name = name.trim(),
                        kind = kind,
                        lender = lender.trim(),
                        amount = amount,
                        dayOfMonth = debitDay,
                        accountId = accountId,
                        startMonth = start,
                        totalInstallments = total,
                        paidMonths = paidMonths,
                        active = active,
                        notes = notes.trim()
                    )
                )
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
                        if (existing == null) "New fixed payment" else "Edit fixed payment",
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
                    DropdownField(
                        label = "Type",
                        options = FixedKind.entries.toList(),
                        selected = kind,
                        display = { "${it.emoji}  ${it.label}" },
                        onSelect = { kind = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = null },
                        label = { Text("Name") },
                        placeholder = { Text(namePlaceholder) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lender,
                        onValueChange = { lender = it },
                        label = { Text("$lenderLabel (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { raw -> Fmt.cleanAmountInput(raw)?.let { amountText = it; error = null } },
                        label = { Text("Monthly amount") },
                        prefix = { Text(currency) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    DateField(
                        label = "First payment date",
                        date = startDate,
                        onChange = {
                            startDate = it
                            debitDay = it.dayOfMonth
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownField(
                        label = "Debited on (day of every month)",
                        options = (1..31).toList(),
                        selected = debitDay,
                        display = { Fmt.ordinal(it) },
                        onSelect = { debitDay = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownField(
                        label = "Debited from",
                        options = accounts,
                        selected = accounts.find { it.id == accountId } ?: accounts.first(),
                        display = { it.name },
                        onSelect = { accountId = it.id },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = totalText,
                        onValueChange = { if (digitsOnly(it)) totalText = it },
                        label = { Text("Total number of months (tenure)") },
                        supportingText = { Text("Leave empty if it continues every month, like rent.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (existing == null) {
                        OutlinedTextField(
                            value = alreadyPaidText,
                            onValueChange = { if (digitsOnly(it)) alreadyPaidText = it },
                            label = { Text("Installments already paid") },
                            supportingText = { Text("For a loan that started before you used this app.") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        placeholder = { Text("Loan account no., interest rate, maturity date…") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (existing != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Active (show on calendar and remind me)", modifier = Modifier.weight(1f))
                            Switch(checked = active, onCheckedChange = { active = it })
                        }
                    }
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
                    Text("Save", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${existing.name}\"?") },
            text = { Text("It will be removed from the calendar. Payments you already recorded stay in your history.") },
            confirmButton = {
                TextButton(onClick = {
                    repo.deleteFixed(existing.id)
                    confirmDelete = false
                    onDismiss()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}
