@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fazilsiyad.moneymanager.ui

import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fazilsiyad.moneymanager.data.AppData
import com.fazilsiyad.moneymanager.data.Repository
import com.fazilsiyad.moneymanager.notify.Reminders
import com.fazilsiyad.moneymanager.util.Fmt
import java.time.LocalDate

@Composable
fun SettingsScreen(data: AppData, repo: Repository, onBack: () -> Unit) {
    val context = LocalContext.current
    val s = data.settings
    var currency by remember(s) { mutableStateOf(s.currency) }
    var budgetText by remember(s) { mutableStateOf(if (s.monthlyBudget > 0) Fmt.plain(s.monthlyBudget) else "") }
    val splitTexts = remember(s) { mutableStateListOf(*s.splitPercents.map { it.toString() }.toTypedArray()) }
    var reminders by remember(s) { mutableStateOf(s.remindersEnabled) }
    var remindDays by remember(s) { mutableStateOf(s.remindDaysBefore) }
    val names = remember(data.accounts) { mutableStateListOf(*data.accounts.map { it.name }.toTypedArray()) }
    val openings = remember(data.accounts) {
        mutableStateListOf(*data.accounts.map { Fmt.plain(it.openingBalance) }.toTypedArray())
    }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(repo.exportCsv().toByteArray()) }
            }.onSuccess { toast("Exported to CSV") }.onFailure { toast("Export failed") }
        }
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(repo.exportJson().toByteArray()) }
            }.onSuccess { toast("Backup saved") }.onFailure { toast("Backup failed") }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            if (text != null && repo.importJson(text)) toast("Backup restored") else toast("That file isn't a valid backup")
        }
    }

    fun save() {
        val splits = splitTexts.map { it.toIntOrNull() ?: -1 }
        val budget = if (budgetText.isBlank()) 0.0 else budgetText.toDoubleOrNull()
        val openingValues = openings.map { if (it.isBlank()) 0.0 else it.replace(',', '.').toDoubleOrNull() }
        when {
            splits.any { it < 0 } || splits.sum() != 100 -> error = "Split percentages must add up to 100"
            budget == null -> error = "Budget must be a number"
            openingValues.any { it == null } -> error = "Opening balances must be numbers"
            names.any { it.isBlank() } -> error = "Every account needs a name"
            else -> {
                error = null
                repo.saveSettings(
                    s.copy(
                        currency = currency.ifBlank { "₹" },
                        monthlyBudget = budget,
                        splitPercents = splits,
                        remindersEnabled = reminders,
                        remindDaysBefore = remindDays
                    )
                )
                repo.saveAccounts(
                    data.accounts.mapIndexed { i, a ->
                        a.copy(name = names[i].trim(), openingBalance = openingValues[i] ?: 0.0)
                    }
                )
                toast("Settings saved")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = { TextButton(onClick = { save() }) { Text("Save") } }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            SectionCard(title = "Your 3 accounts") {
                Text(
                    "Rename them to match how you split your money, e.g. Salary account, Savings, Cash. " +
                        "Opening balance is what each account held when you started using the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                data.accounts.forEachIndexed { i, a ->
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = names.getOrElse(i) { "" },
                        onValueChange = { names[i] = it },
                        label = { Text("Account ${i + 1} name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = openings.getOrElse(i) { "" },
                        onValueChange = { raw -> Fmt.cleanAmountInput(raw)?.let { openings[i] = it } },
                        label = { Text("Opening balance") },
                        prefix = { Text(currency) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        supportingText = { Text("Current balance: " + Fmt.money(data.balanceOf(a.id), s.currency)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            SectionCard(title = "Income split") {
                Text(
                    "When you add income with \"Split across my accounts\" ticked, it is shared by these percentages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    splitTexts.indices.forEach { i ->
                        OutlinedTextField(
                            value = splitTexts[i],
                            onValueChange = { v -> if (v.length <= 3 && v.all { it.isDigit() }) splitTexts[i] = v },
                            label = { Text(names.getOrElse(i) { "Account ${i + 1}" }, maxLines = 1) },
                            suffix = { Text("%") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                val sum = splitTexts.sumOf { it.toIntOrNull() ?: 0 }
                Text(
                    "Total: $sum%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (sum == 100) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                )
            }

            SectionCard(title = "Budget & currency") {
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { raw -> Fmt.cleanAmountInput(raw)?.let { budgetText = it } },
                    label = { Text("Monthly spending budget (optional)") },
                    prefix = { Text(currency) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = currency,
                    onValueChange = { if (it.length <= 4) currency = it },
                    label = { Text("Currency symbol") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SectionCard(title = "Payment reminders") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Notify me before EMIs, rent and deposits", modifier = Modifier.weight(1f))
                    Switch(checked = reminders, onCheckedChange = { reminders = it })
                }
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "Remind me this many days before",
                    options = (1..10).toList(),
                    selected = remindDays,
                    display = { if (it == 1) "1 day" else "$it days" },
                    onSelect = { remindDays = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (!Reminders.hasPermission(context)) {
                            toast("Allow notifications for Money Manager in your phone settings")
                        } else {
                            val n = Reminders.checkAndNotify(context, force = true)
                            toast(if (n == 0) "Nothing due soon" else "Sent a reminder for $n payment(s)")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Send a test reminder now") }
            }

            SectionCard(title = "Your data") {
                Text(
                    "Everything is stored only on this phone. Make a backup now and then, " +
                        "and keep it in Google Drive or send it to yourself.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val stamp = LocalDate.now().toString()
                OutlinedButton(onClick = { csvLauncher.launch("money-manager-$stamp.csv") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Export transactions to CSV (Excel)")
                }
                OutlinedButton(onClick = { backupLauncher.launch("money-manager-backup-$stamp.json") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Back up all data")
                }
                OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Restore from backup")
                }
                TextButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete all data", color = MaterialTheme.colorScheme.error)
                }
            }

            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) { Text("Save settings") }
            Text(
                "Money Manager · works offline · ${data.txns.size} transactions, ${data.fixed.size} fixed payments",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete all data?") },
            text = { Text("All transactions, EMIs, deposits and settings will be permanently erased from this phone. Make a backup first if you might need them.") },
            confirmButton = {
                TextButton(onClick = {
                    repo.clearAll()
                    confirmClear = false
                    toast("All data deleted")
                }) { Text("Delete everything", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}
