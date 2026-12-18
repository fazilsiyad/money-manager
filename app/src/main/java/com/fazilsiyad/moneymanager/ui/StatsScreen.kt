@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fazilsiyad.moneymanager.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fazilsiyad.moneymanager.data.AppData
import com.fazilsiyad.moneymanager.data.Categories
import com.fazilsiyad.moneymanager.data.TxnType
import com.fazilsiyad.moneymanager.util.Fmt
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun StatsScreen(data: AppData) {
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    val currency = data.settings.currency
    val monthTxns = data.monthTxns(month)
    val expenses = monthTxns.filter { it.type == TxnType.EXPENSE }
    val spent = expenses.sumOf { it.amount }
    val earned = monthTxns.filter { it.type == TxnType.INCOME }.sumOf { it.amount }
    val byCategory = expenses.groupBy { it.category }
        .map { (cat, list) -> cat to list.sumOf { it.amount } }
        .sortedByDescending { it.second }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MonthSwitcher(month = month, onChange = { month = it })

        SectionCard(title = null) {
            Row(Modifier.fillMaxWidth()) {
                StatTile("Income", Fmt.money(earned, currency), AppColors.Income, Modifier.weight(1f))
                StatTile("Spent", Fmt.money(spent, currency), AppColors.Expense, Modifier.weight(1f))
                StatTile(
                    "Saved",
                    Fmt.money(earned - spent, currency),
                    if (earned >= spent) MaterialTheme.colorScheme.primary else AppColors.Overdue,
                    Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            val today = LocalDate.now()
            val daysCounted = when {
                month == YearMonth.from(today) -> today.dayOfMonth
                month.isAfter(YearMonth.from(today)) -> 1
                else -> month.lengthOfMonth()
            }
            val biggest = expenses.maxByOrNull { it.amount }
            Text(
                "Daily average: ${Fmt.money(spent / daysCounted, currency)}" +
                    if (earned > 0) " · Savings rate: ${(((earned - spent) / earned) * 100).toInt()}%" else "",
                style = MaterialTheme.typography.bodySmall
            )
            if (biggest != null) {
                Text(
                    "Biggest expense: ${Fmt.money(biggest.amount, currency)} on ${biggest.category}" +
                        (if (biggest.note.isNotBlank()) " (${biggest.note})" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        SectionCard(title = "Where your money went") {
            if (byCategory.isEmpty()) {
                Text(
                    "No expenses this month.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Donut(
                        values = byCategory.map { it.second },
                        colors = byCategory.indices.map { AppColors.chart[it % AppColors.chart.size] }
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Spent", style = MaterialTheme.typography.labelMedium)
                        Text(Fmt.money(spent, currency), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                byCategory.forEachIndexed { i, (cat, amount) ->
                    val share = (amount / spent).toFloat()
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${Categories.emoji(cat)}  $cat", modifier = Modifier.weight(1f))
                            Text(
                                "${Fmt.money(amount, currency)}  ·  ${(share * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { share },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = AppColors.chart[i % AppColors.chart.size]
                        )
                    }
                }
            }
        }

        val budget = data.settings.monthlyBudget
        if (budget > 0) {
            SectionCard(title = "Budget") {
                val ratio = (spent / budget).toFloat()
                Text(
                    if (spent <= budget) {
                        "${Fmt.money(budget - spent, currency)} left of ${Fmt.money(budget, currency)}"
                    } else {
                        "Over budget by ${Fmt.money(spent - budget, currency)}"
                    }
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = if (ratio > 1f) AppColors.Overdue else if (ratio > 0.8f) AppColors.Upcoming else MaterialTheme.colorScheme.primary
                )
            }
        }

        SectionCard(title = "Last 6 months") {
            val months = (5 downTo 0).map { month.minusMonths(it.toLong()) }
            val points = months.map { Triple(it.format(Fmt.monthTiny), data.earned(it), data.spent(it)) }
            IncomeExpenseBars(points)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(AppColors.Income, "Income")
                LegendDot(AppColors.Expense, "Spent")
            }
        }

        SectionCard(title = "Account balances") {
            data.accounts.forEach { a ->
                Row(Modifier.padding(vertical = 4.dp)) {
                    Text(a.name, modifier = Modifier.weight(1f))
                    Text(Fmt.money(data.balanceOf(a.id), currency), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Donut(values: List<Double>, colors: List<Color>) {
    val total = values.sum()
    Canvas(Modifier.size(170.dp)) {
        val stroke = 28.dp.toPx()
        var start = -90f
        values.forEachIndexed { i, v ->
            val sweep = if (total > 0) (v / total * 360.0).toFloat() else 0f
            drawArc(
                color = colors[i],
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke)
            )
            start += sweep
        }
    }
}

@Composable
private fun IncomeExpenseBars(points: List<Triple<String, Double, Double>>) {
    val max = points.maxOfOrNull { maxOf(it.second, it.third) }?.takeIf { it > 0 } ?: 1.0
    Column {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val groupWidth = size.width / points.size
            val barWidth = groupWidth * 0.3f
            val radius = CornerRadius(6f, 6f)
            points.forEachIndexed { i, p ->
                val x = i * groupWidth + groupWidth * 0.15f
                val incomeHeight = (p.second / max * size.height).toFloat()
                val spentHeight = (p.third / max * size.height).toFloat()
                drawRoundRect(
                    color = AppColors.Income,
                    topLeft = Offset(x, size.height - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = radius
                )
                drawRoundRect(
                    color = AppColors.Expense,
                    topLeft = Offset(x + barWidth + groupWidth * 0.1f, size.height - spentHeight),
                    size = Size(barWidth, spentHeight),
                    cornerRadius = radius
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            points.forEach {
                Text(
                    it.first,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        Spacer(Modifier.width(1.dp))
    }
}
