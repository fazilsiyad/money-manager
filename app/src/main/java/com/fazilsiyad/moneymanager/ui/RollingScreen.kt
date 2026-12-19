@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fazilsiyad.moneymanager.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fazilsiyad.moneymanager.data.AppData
import com.fazilsiyad.moneymanager.data.RollingCredit
import com.fazilsiyad.moneymanager.data.RollingData
import com.fazilsiyad.moneymanager.data.RollingSplit
import com.fazilsiyad.moneymanager.data.Repository
import com.fazilsiyad.moneymanager.util.Fmt
import com.fazilsiyad.moneymanager.util.PinStore
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private fun dayName(day: Int): String =
    DayOfWeek.of(day.coerceIn(1, 7)).getDisplayName(TextStyle.FULL, Locale.getDefault())

/** The Rolling tab: shows the PIN pad until unlocked, then the rolling-capital dashboard. */
@Composable
fun RollingTab(
    data: AppData,
    repo: Repository,
    unlocked: Boolean,
    onUnlock: () -> Unit,
    onLock: () -> Unit
) {
    val context = LocalContext.current
    var gateKey by remember { mutableStateOf(0) }
    var confirmForgot by remember { mutableStateOf(false) }

    if (!unlocked) {
        key(gateKey) {
            PinGate(onUnlocked = onUnlock, onForgot = { confirmForgot = true })
        }
    } else {
        SecureWindow()
        RollingScreen(data = data, repo = repo, onLock = onLock)
    }

    if (confirmForgot) {
        AlertDialog(
            onDismissRequest = { confirmForgot = false },
            title = { Text("Reset your PIN?") },
            text = {
                Text(
                    "To keep this tab private, resetting the PIN also erases everything in Rolling: " +
                        "capital, weekly credits and split targets. Your expenses, EMIs and accounts are not affected."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    repo.clearRolling()
                    PinStore.clear(context)
                    confirmForgot = false
                    gateKey++
                    Toast.makeText(context, "Rolling data erased. Create a new PIN.", Toast.LENGTH_SHORT).show()
                }) { Text("Erase and reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmForgot = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun RollingScreen(data: AppData, repo: Repository, onLock: () -> Unit) {
    val context = LocalContext.current
    val r = data.rolling
    val currency = data.settings.currency
    val today = LocalDate.now()
    var editCapital by remember { mutableStateOf(false) }
    var editSplits by remember { mutableStateOf(false) }
    var addCredit by remember { mutableStateOf(false) }
    var editingCredit by remember { mutableStateOf<RollingCredit?>(null) }
    var changePin by remember { mutableStateOf(false) }

    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekEnd = weekStart.plusDays(6)
    val thisWeek = r.creditedBetween(weekStart, weekEnd)
    val month = YearMonth.from(today)
    val thisMonth = r.creditedBetween(month.atDay(1), month.atEndOfMonth())
    val total = r.totalCredited
    val firstCredit = r.credits.minOfOrNull { it.date }
    val weeksActive = if (firstCredit == null) 0L else (ChronoUnit.WEEKS.between(firstCredit, today) + 1).coerceAtLeast(1)
    val avgWeekly = if (weeksActive > 0) total / weeksActive else 0.0
    val next = r.nextCreditDate(today)
    val m = { v: Double -> Fmt.money(v, currency) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (r.isEmpty) {
            SectionCard(title = "🔁 Set up your rolling capital", containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    "Enter your total capital, how much of it is your own money, and the amount " +
                        "credited to you every week. Then set how each credit is split.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(onClick = { editCapital = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Set up capital & weekly amount")
                }
            }
        }

        // ---- Capital ----
        SectionCard(title = null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Capital", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { editCapital = true }) { Text("Edit") }
            }
            Row(Modifier.fillMaxWidth()) {
                StatTile("Total capital", m(r.totalCapital), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatTile("Personal capital", m(r.personalCapital), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                StatTile("Others' capital", m(r.othersCapital), AppColors.chart[2], Modifier.weight(1f))
                StatTile("Your share", "${(r.personalShare * 100).roundToInt()}%", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
            if (r.totalCapital > 0) {
                Spacer(Modifier.height(10.dp))
                val share = r.personalShare.toFloat()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                ) {
                    if (share > 0f) {
                        Box(
                            Modifier
                                .weight(share)
                                .height(12.dp)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    if (share < 1f) {
                        Box(
                            Modifier
                                .weight(1f - share)
                                .height(12.dp)
                                .background(AppColors.chart[2])
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot(MaterialTheme.colorScheme.primary, "Personal")
                    LegendDot(AppColors.chart[2], "Others")
                }
            }
        }

        // ---- Weekly credits ----
        SectionCard(title = "Weekly credit") {
            Text(
                if (r.weeklyAmount > 0) "${m(r.weeklyAmount)} expected every ${dayName(r.creditDay)}"
                else "Set your weekly amount with Edit above.",
                style = MaterialTheme.typography.bodyMedium
            )
            val days = ChronoUnit.DAYS.between(today, next)
            Text(
                "Next credit: ${next.format(Fmt.dayWithWeek)}" + if (days == 0L) " (today)" else " (in $days days)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (r.weeklyAmount > 0) {
                Spacer(Modifier.height(10.dp))
                val ratio = (thisWeek / r.weeklyAmount).toFloat()
                Text("This week: ${m(thisWeek)} of ${m(r.weeklyAmount)}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (ratio >= 1f) AppColors.Paid else AppColors.Upcoming
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { addCredit = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Record weekly credit")
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                StatTile("This month", m(thisMonth), AppColors.Income, Modifier.weight(1f))
                StatTile("Total credited", m(total), AppColors.Income, Modifier.weight(1f))
                StatTile("Avg / week", m(avgWeekly), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
            if (r.totalCapital > 0) {
                Spacer(Modifier.height(8.dp))
                val returnPct = total / r.totalCapital * 100
                val weeklyYield = r.weeklyAmount / r.totalCapital * 100
                Text(
                    "Return so far: ${String.format(Locale.US, "%.1f", returnPct)}% of capital · " +
                        "weekly yield ${String.format(Locale.US, "%.2f", weeklyYield)}%",
                    style = MaterialTheme.typography.bodySmall
                )
                if (r.personalShare < 1.0 && total > 0) {
                    Text(
                        "Your share of credits by capital: ${m(total * r.personalShare)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // ---- Split targets ----
        SectionCard(title = null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Split targets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { editSplits = true }) { Text("Edit") }
            }
            Text(
                "Every credit is shared by these percentages.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            r.splits.forEachIndexed { i, s ->
                val allocated = total * s.percent / 100.0
                val perWeek = r.weeklyAmount * s.percent / 100.0
                val color = AppColors.chart[i % AppColors.chart.size]
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(color, "")
                    Spacer(Modifier.width(4.dp))
                    Text("${s.name} · ${s.percent}%", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(m(allocated), fontWeight = FontWeight.SemiBold)
                }
                if (s.target > 0) {
                    val progress = (allocated / s.target).toFloat()
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = color
                    )
                    val left = s.target - allocated
                    val eta = if (left > 0 && perWeek > 0) " · about ${ceil(left / perWeek).toInt()} weeks to go" else ""
                    Text(
                        if (left <= 0) "Target ${m(s.target)} reached 🎉"
                        else "Target ${m(s.target)} · ${m(left)} left$eta",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (perWeek > 0) {
                    Text(
                        "${m(perWeek)} per week",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // ---- Last 8 weeks ----
        if (r.credits.isNotEmpty()) {
            SectionCard(title = "Last 8 weeks") {
                val weeks = (7 downTo 0).map { weekStart.minusWeeks(it.toLong()) }
                val values = weeks.map { r.creditedBetween(it, it.plusDays(6)) }
                WeeklyBars(values = values, expected = r.weeklyAmount)
                Row(Modifier.fillMaxWidth()) {
                    weeks.forEach {
                        Text(
                            it.format(Fmt.shortDay),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }

            SectionCard(title = "Credits") {
                r.credits.sortedByDescending { it.date }.take(20).forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(c.date.format(Fmt.dayWithWeek), style = MaterialTheme.typography.bodyMedium)
                            if (c.note.isNotBlank()) {
                                Text(
                                    c.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text("+" + m(c.amount), color = AppColors.Income, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { editingCredit = c }) { Text("Edit") }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onLock, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Lock, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Lock now")
            }
            OutlinedButton(onClick = { changePin = true }, modifier = Modifier.weight(1f)) { Text("Change PIN") }
        }
        Text(
            "This tab locks whenever you leave it or close the app, and screenshots are blocked while it's open. " +
                "Note: backup files from Settings include this data without a PIN.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
    }

    if (editCapital) {
        CapitalDialog(r, currency, onDismiss = { editCapital = false }, onSave = {
            repo.saveRolling(it)
            editCapital = false
        })
    }
    if (editSplits) {
        SplitsDialog(r, currency, onDismiss = { editSplits = false }, onSave = {
            repo.saveRolling(r.copy(splits = it))
            editSplits = false
        })
    }
    if (addCredit) {
        CreditDialog(data = data, existing = null, defaultAmount = r.weeklyAmount, onDismiss = { addCredit = false },
            onSave = { amount, date, note, incomeTo ->
                repo.addRollingCredit(amount, date, note, incomeTo)
                addCredit = false
            })
    }
    editingCredit?.let { c ->
        CreditDialog(data = data, existing = c, defaultAmount = c.amount, onDismiss = { editingCredit = null },
            onSave = { amount, date, note, _ ->
                repo.saveRollingCredit(c.copy(amount = amount, date = date, note = note))
                editingCredit = null
            },
            onDelete = {
                repo.deleteRollingCredit(c.id)
                editingCredit = null
            })
    }
    if (changePin) {
        Dialog(
            onDismissRequest = { changePin = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Surface(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    PinGate(
                        forceSetup = true,
                        onUnlocked = {
                            changePin = false
                            Toast.makeText(context, "PIN changed", Toast.LENGTH_SHORT).show()
                        },
                        onCancel = { changePin = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyBars(values: List<Double>, expected: Double) {
    val max = maxOf(values.maxOrNull() ?: 0.0, expected).takeIf { it > 0 } ?: 1.0
    val lineColor = MaterialTheme.colorScheme.outline
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        val slot = size.width / values.size
        val barWidth = slot * 0.55f
        values.forEachIndexed { i, v ->
            val h = (v / max * size.height).toFloat()
            drawRoundRect(
                color = if (expected > 0 && v >= expected) AppColors.Paid else AppColors.Income.copy(alpha = 0.7f),
                topLeft = Offset(i * slot + (slot - barWidth) / 2, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
        if (expected > 0) {
            val y = (size.height - expected / max * size.height).toFloat()
            drawLine(color = lineColor, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 2f)
        }
    }
}

@Composable
private fun CapitalDialog(r: RollingData, currency: String, onDismiss: () -> Unit, onSave: (RollingData) -> Unit) {
    var totalText by remember { mutableStateOf(if (r.totalCapital > 0) Fmt.plain(r.totalCapital) else "") }
    var personalText by remember { mutableStateOf(if (r.personalCapital > 0) Fmt.plain(r.personalCapital) else "") }
    var weeklyText by remember { mutableStateOf(if (r.weeklyAmount > 0) Fmt.plain(r.weeklyAmount) else "") }
    var day by remember { mutableStateOf(r.creditDay) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Capital & weekly credit") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MoneyField("Total capital in rolling", totalText, currency) { totalText = it }
                MoneyField("Your personal capital", personalText, currency) { personalText = it }
                MoneyField("Amount credited every week", weeklyText, currency) { weeklyText = it }
                DropdownField(
                    label = "Credited on",
                    options = (1..7).toList(),
                    selected = day,
                    display = { dayName(it) },
                    onSelect = { day = it },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val total = totalText.toDoubleOrNull() ?: 0.0
                val personal = personalText.toDoubleOrNull() ?: 0.0
                val weekly = weeklyText.toDoubleOrNull() ?: 0.0
                if (personal > total) {
                    error = "Personal capital can't be more than the total"
                } else {
                    onSave(r.copy(totalCapital = total, personalCapital = personal, weeklyAmount = weekly, creditDay = day))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MoneyField(label: String, value: String, currency: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> Fmt.cleanAmountInput(raw)?.let(onChange) },
        label = { Text(label) },
        prefix = { Text(currency) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

private data class SplitDraft(val name: String, val percent: String, val target: String)

@Composable
private fun SplitsDialog(r: RollingData, currency: String, onDismiss: () -> Unit, onSave: (List<RollingSplit>) -> Unit) {
    val rows = remember {
        mutableStateListOf(*r.splits.map {
            SplitDraft(it.name, it.percent.toString(), if (it.target > 0) Fmt.plain(it.target) else "")
        }.toTypedArray())
    }
    var error by remember { mutableStateOf<String?>(null) }
    val sum = rows.sumOf { it.percent.toIntOrNull() ?: 0 }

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
                        "Split targets",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Name each bucket, give it a share of every credit, and optionally a target amount.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    rows.forEachIndexed { i, row ->
                        SectionCard(title = null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = row.name,
                                    onValueChange = { rows[i] = row.copy(name = it) },
                                    label = { Text("Bucket name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (rows.size > 1) {
                                    IconButton(onClick = { rows.removeAt(i) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove")
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = row.percent,
                                    onValueChange = { v -> if (v.length <= 3 && v.all { it.isDigit() }) rows[i] = row.copy(percent = v) },
                                    label = { Text("Share") },
                                    suffix = { Text("%") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = row.target,
                                    onValueChange = { raw -> Fmt.cleanAmountInput(raw)?.let { rows[i] = row.copy(target = it) } },
                                    label = { Text("Target (optional)") },
                                    prefix = { Text(currency) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1.4f)
                                )
                            }
                        }
                    }
                    if (rows.size < 6) {
                        OutlinedButton(onClick = { rows.add(SplitDraft("", "0", "")) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add bucket")
                        }
                    }
                    Text(
                        "Total: $sum%",
                        color = if (sum == 100) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                Button(
                    onClick = {
                        when {
                            rows.any { it.name.isBlank() } -> error = "Every bucket needs a name"
                            sum != 100 -> error = "Shares must add up to 100%"
                            else -> onSave(rows.map {
                                RollingSplit(it.name.trim(), it.percent.toIntOrNull() ?: 0, it.target.toDoubleOrNull() ?: 0.0)
                            })
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(52.dp)
                ) { Text("Save") }
            }
        }
    }
}

@Composable
private fun CreditDialog(
    data: AppData,
    existing: RollingCredit?,
    defaultAmount: Double,
    onDismiss: () -> Unit,
    onSave: (amount: Double, date: LocalDate, note: String, incomeTo: Long?) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val currency = data.settings.currency
    var amountText by remember { mutableStateOf(if (defaultAmount > 0) Fmt.plain(defaultAmount) else "") }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var alsoIncome by remember { mutableStateOf(false) }
    var accountId by remember { mutableStateOf(data.accounts.first().id) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Record weekly credit" else "Edit credit") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MoneyField("Amount credited", amountText, currency) { amountText = it; error = null }
                DateField(label = "Date", date = date, onChange = { date = it }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (existing == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoIncome, onCheckedChange = { alsoIncome = it })
                        Text("Also add as income to an account", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (alsoIncome) {
                        DropdownField(
                            label = "Account",
                            options = data.accounts,
                            selected = data.accounts.find { it.id == accountId } ?: data.accounts.first(),
                            display = { it.name },
                            onSelect = { accountId = it.id },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Delete this credit", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = amountText.toDoubleOrNull()
                if (amount == null || amount <= 0.0) {
                    error = "Enter the amount"
                } else {
                    onSave(amount, date, note.trim(), if (alsoIncome) accountId else null)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
