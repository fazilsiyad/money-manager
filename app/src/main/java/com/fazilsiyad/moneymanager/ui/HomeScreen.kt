@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fazilsiyad.moneymanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fazilsiyad.moneymanager.data.AppData
import com.fazilsiyad.moneymanager.data.DueItem
import com.fazilsiyad.moneymanager.data.Repository
import com.fazilsiyad.moneymanager.data.Txn
import com.fazilsiyad.moneymanager.data.TxnType
import com.fazilsiyad.moneymanager.util.Fmt
import java.time.LocalDate
import java.time.YearMonth

fun statusColor(item: DueItem, today: LocalDate): Color = when {
    item.paid -> AppColors.Paid
    item.date.isBefore(today) -> AppColors.Overdue
    item.fixed.kind.isSaving -> AppColors.Saving
    else -> AppColors.Upcoming
}

@Composable
fun HomeScreen(
    data: AppData,
    repo: Repository,
    onAddOn: (LocalDate) -> Unit,
    onEditTxn: (Txn) -> Unit,
    onOpenFixed: () -> Unit,
    onAddFixed: (LocalDate?) -> Unit
) {
    val today = LocalDate.now()
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var selected by rememberSaveable { mutableStateOf(today) }
    val currency = data.settings.currency

    val monthDue = remember(data, month) { data.dueItems(month.atDay(1), month.atEndOfMonth()) }
    val dueByDate = remember(monthDue) { monthDue.groupBy { it.date } }
    val spendDays = remember(data, month) {
        data.txns.filter { it.type == TxnType.EXPENSE && YearMonth.from(it.date) == month }.map { it.date }.toSet()
    }
    val alerts = remember(data, today) {
        data.dueItems(today.minusMonths(2), today.plusDays(data.settings.remindDaysBefore.toLong()))
            .filter { !it.paid }
    }
    val dayDue = remember(data, selected) { data.dueItems(selected, selected) }
    val dayTxns = remember(data, selected) {
        data.txns.filter { it.date == selected && it.fixedId == null }.sortedByDescending { it.id }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CalendarCard(
            month = month,
            today = today,
            selected = selected,
            dueByDate = dueByDate,
            spendDays = spendDays,
            onMonth = { month = it },
            onSelect = { selected = it }
        )

        if (data.fixed.isEmpty()) {
            SetupCard(onAddFixed = { onAddFixed(null) })
        }

        if (alerts.isNotEmpty()) {
            AlertsCard(
                alerts = alerts,
                currency = currency,
                today = today,
                onPaid = { repo.setPaid(it.fixed.id, it.month, true) },
                onOpen = {
                    selected = it.date
                    month = YearMonth.from(it.date)
                }
            )
        }

        DayCard(
            date = selected,
            today = today,
            due = dayDue,
            txns = dayTxns,
            data = data,
            onTogglePaid = { repo.setPaid(it.fixed.id, it.month, !it.paid) },
            onAdd = { onAddOn(selected) },
            onAddFixed = { onAddFixed(selected) },
            onEditTxn = onEditTxn
        )

        MonthSummaryCard(data = data, month = month, monthDue = monthDue, onOpenFixed = onOpenFixed)
        AccountsCard(data = data)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CalendarCard(
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    dueByDate: Map<LocalDate, List<DueItem>>,
    spendDays: Set<LocalDate>,
    onMonth: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit
) {
    SectionCard(title = null) {
        MonthSwitcher(month = month, onChange = onMonth)
        Row(Modifier.fillMaxWidth()) {
            listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                Text(
                    it,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val offset = month.atDay(1).dayOfWeek.value % 7 // Sunday first
        val days = month.lengthOfMonth()
        val rows = (offset + days + 6) / 7
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val dayNumber = r * 7 + c - offset + 1
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(0.92f)
                            .padding(2.dp)
                    ) {
                        if (dayNumber in 1..days) {
                            val date = month.atDay(dayNumber)
                            DayCell(
                                date = date,
                                today = today,
                                isSelected = date == selected,
                                due = dueByDate[date].orEmpty(),
                                spent = date in spendDays,
                                onClick = { onSelect(date) }
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            LegendDot(AppColors.Overdue, "Overdue")
            LegendDot(AppColors.Upcoming, "Due")
            LegendDot(AppColors.Saving, "Deposit")
            LegendDot(AppColors.Paid, "Paid")
            LegendDot(MaterialTheme.colorScheme.outline, "Spent")
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    today: LocalDate,
    isSelected: Boolean,
    due: List<DueItem>,
    spent: Boolean,
    onClick: () -> Unit
) {
    val unpaid = due.filter { !it.paid }
    val background = when {
        isSelected -> MaterialTheme.colorScheme.primary
        unpaid.any { it.date.isBefore(today) } -> AppColors.Overdue.copy(alpha = 0.18f)
        unpaid.isNotEmpty() -> AppColors.Upcoming.copy(alpha = 0.18f)
        due.isNotEmpty() -> AppColors.Paid.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(10.dp)
    val todayBorder = if (date == today && !isSelected) {
        Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
    } else {
        Modifier
    }
    Column(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(background)
            .then(todayBorder)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "${date.dayOfMonth}",
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (date == today || due.isNotEmpty()) FontWeight.Bold else FontWeight.Normal
        )
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.height(6.dp)) {
            due.take(3).forEach { item ->
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White else statusColor(item, today))
                )
            }
            if (due.isEmpty() && spent) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(textColor.copy(alpha = 0.45f))
                )
            }
        }
    }
}

@Composable
private fun AlertsCard(
    alerts: List<DueItem>,
    currency: String,
    today: LocalDate,
    onPaid: (DueItem) -> Unit,
    onOpen: (DueItem) -> Unit
) {
    val overdue = alerts.count { it.date.isBefore(today) }
    val title = if (overdue > 0) "⚠️ $overdue overdue, ${alerts.size - overdue} coming up" else "🔔 Upcoming payments"
    SectionCard(title = title, containerColor = AppColors.Upcoming.copy(alpha = 0.10f)) {
        alerts.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(item) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmojiBadge(item.fixed.kind.emoji, background = statusColor(item, today).copy(alpha = 0.2f), diameter = 36)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.fixed.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${Fmt.money(item.fixed.amount, currency)} · ${item.date.format(Fmt.shortDay)} · ${Fmt.dueLabel(item.date, today)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor(item, today)
                    )
                }
                TextButton(onClick = { onPaid(item) }) { Text("Mark paid") }
            }
        }
    }
}

@Composable
private fun DayCard(
    date: LocalDate,
    today: LocalDate,
    due: List<DueItem>,
    txns: List<Txn>,
    data: AppData,
    onTogglePaid: (DueItem) -> Unit,
    onAdd: () -> Unit,
    onAddFixed: () -> Unit,
    onEditTxn: (Txn) -> Unit
) {
    val currency = data.settings.currency
    val dayTotal = txns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amount }
    SectionCard(title = if (date == today) "Today · " + date.format(Fmt.day) else date.format(Fmt.dayWithWeek)) {
        if (due.isEmpty() && txns.isEmpty()) {
            Text(
                "Nothing scheduled or spent on this day.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        due.forEach { item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmojiBadge(item.fixed.kind.emoji, background = statusColor(item, today).copy(alpha = 0.2f))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.fixed.name, fontWeight = FontWeight.SemiBold)
                    val from = data.accountName(item.fixed.accountId)
                    Text(
                        "${item.fixed.kind.label} · from $from",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(Fmt.money(item.fixed.amount, currency), fontWeight = FontWeight.Medium)
                }
                if (item.paid) {
                    OutlinedButton(onClick = { onTogglePaid(item) }) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AppColors.Paid, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Paid")
                    }
                } else {
                    FilledTonalButton(onClick = { onTogglePaid(item) }) { Text("Mark paid") }
                }
            }
        }
        if (due.isNotEmpty() && txns.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 6.dp))
        txns.forEach { t -> TxnRow(t, data) { onEditTxn(t) } }
        if (dayTotal > 0) {
            Text(
                "Spent this day: " + Fmt.money(dayTotal, currency),
                style = MaterialTheme.typography.labelLarge,
                color = AppColors.Expense,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Add expense on this day")
        }
        OutlinedButton(onClick = onAddFixed, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Event, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Schedule EMI / rent / FD on this date")
        }
    }
}

@Composable
private fun SetupCard(onAddFixed: () -> Unit) {
    SectionCard(
        title = "📅 Add your EMIs, rent & deposits",
        containerColor = MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            "Name each loan (e.g. \"SBI Home Loan\"), set the date it's debited every month " +
                "and the account it comes from. It will be marked on this calendar and " +
                "you'll get a reminder before every payment.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(10.dp))
        FilledTonalButton(onClick = onAddFixed, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Add EMI / rent / FD")
        }
    }
}

@Composable
private fun MonthSummaryCard(data: AppData, month: YearMonth, monthDue: List<DueItem>, onOpenFixed: () -> Unit) {
    val currency = data.settings.currency
    val spent = data.spent(month)
    val earned = data.earned(month)
    val fixedTotal = monthDue.sumOf { it.fixed.amount }
    val fixedPaid = monthDue.filter { it.paid }.sumOf { it.fixed.amount }
    SectionCard(title = month.format(Fmt.month) + " at a glance") {
        Row(Modifier.fillMaxWidth()) {
            StatTile("Income", Fmt.money(earned, currency), AppColors.Income, Modifier.weight(1f))
            StatTile("Spent", Fmt.money(spent, currency), AppColors.Expense, Modifier.weight(1f))
            StatTile(
                "Left",
                Fmt.money(earned - spent, currency),
                if (earned - spent >= 0) MaterialTheme.colorScheme.primary else AppColors.Overdue,
                Modifier.weight(1f)
            )
        }
        val budget = data.settings.monthlyBudget
        if (budget > 0) {
            Spacer(Modifier.height(12.dp))
            val ratio = (spent / budget).toFloat()
            Text(
                "Budget: ${Fmt.money(spent, currency)} of ${Fmt.money(budget, currency)} (${(ratio * 100).toInt()}%)",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { ratio.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (ratio > 1f) AppColors.Overdue else if (ratio > 0.8f) AppColors.Upcoming else MaterialTheme.colorScheme.primary
            )
        }
        if (fixedTotal > 0) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenFixed),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Fixed payments: ${Fmt.money(fixedPaid, currency)} paid of ${Fmt.money(fixedTotal, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Text("View", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun AccountsCard(data: AppData) {
    val currency = data.settings.currency
    SectionCard(title = "Accounts") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            data.accounts.forEachIndexed { i, account ->
                val balance = data.balanceOf(account.id)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.chart[i % AppColors.chart.size].copy(alpha = 0.12f))
                        .padding(10.dp)
                ) {
                    Text(
                        account.name,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        Fmt.money(balance, currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (balance < 0) AppColors.Overdue else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Total: " + Fmt.money(data.totalBalance, currency),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End
        )
    }
}
