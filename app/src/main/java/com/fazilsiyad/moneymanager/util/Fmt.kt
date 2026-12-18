package com.fazilsiyad.moneymanager.util

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object Fmt {
    // en-IN groups digits the Indian way: 1,00,000
    private val numberFormat: NumberFormat = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }

    val day: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
    val dayWithWeek: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy")
    val shortDay: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
    val month: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
    val monthShort: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy")
    val monthTiny: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM")

    fun money(amount: Double, symbol: String): String {
        val text = synchronized(numberFormat) { numberFormat.format(kotlin.math.abs(amount)) }
        return (if (amount < 0) "-" else "") + symbol + text
    }

    /** A number for editing in a text field: no grouping, at most two decimals. */
    fun plain(amount: Double): String =
        if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(Locale.US, "%.2f", amount)

    fun ordinal(n: Int): String {
        val suffix = if (n % 100 in 11..13) "th" else when (n % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }

    fun dueLabel(date: LocalDate, today: LocalDate): String {
        val diff = ChronoUnit.DAYS.between(today, date)
        return when {
            diff == 0L -> "Due today"
            diff == 1L -> "Due tomorrow"
            diff > 1L -> "Due in $diff days"
            diff == -1L -> "Overdue by 1 day"
            else -> "Overdue by ${-diff} days"
        }
    }

    /** Accepts typed amounts like "1200", "1200.5" or "1200,50". Returns null to reject the keystroke. */
    fun cleanAmountInput(raw: String): String? {
        val s = raw.replace(',', '.')
        return if (s.isEmpty() || Regex("^\\d{0,9}(\\.\\d{0,2})?$").matches(s)) s else null
    }
}
