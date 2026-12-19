package com.fazilsiyad.moneymanager.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** One bucket that each weekly credit is split into, e.g. "Reinvest 40%". */
data class RollingSplit(
    val name: String,
    val percent: Int,
    /** Goal amount for this bucket; 0 means no target. */
    val target: Double = 0.0
)

/** A weekly (or any) amount credited from the rolling capital. */
data class RollingCredit(
    val id: Long,
    val date: LocalDate,
    val amount: Double,
    val note: String = ""
)

val DEFAULT_ROLLING_SPLITS = listOf(
    RollingSplit("Reinvest", 40),
    RollingSplit("Personal use", 30),
    RollingSplit("Savings", 20),
    RollingSplit("Emergency fund", 10)
)

/** Everything shown in the PIN-locked Rolling tab. */
data class RollingData(
    val totalCapital: Double = 0.0,
    val personalCapital: Double = 0.0,
    val weeklyAmount: Double = 0.0,
    /** Day of the week the credit arrives, 1 = Monday … 7 = Sunday. */
    val creditDay: Int = 5,
    val splits: List<RollingSplit> = DEFAULT_ROLLING_SPLITS,
    val credits: List<RollingCredit> = emptyList()
) {
    val othersCapital: Double get() = (totalCapital - personalCapital).coerceAtLeast(0.0)

    /** Your fraction of the total capital, 0..1. */
    val personalShare: Double
        get() = if (totalCapital > 0) (personalCapital / totalCapital).coerceIn(0.0, 1.0) else 1.0

    val totalCredited: Double get() = credits.sumOf { it.amount }

    val isEmpty: Boolean get() = totalCapital == 0.0 && weeklyAmount == 0.0 && credits.isEmpty()

    fun creditedBetween(from: LocalDate, to: LocalDate): Double =
        credits.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.sumOf { it.amount }

    fun nextCreditDate(today: LocalDate): LocalDate =
        today.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(creditDay.coerceIn(1, 7))))
}
