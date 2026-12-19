package com.fazilsiyad.moneymanager.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class TxnType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer")
}

/** The kinds of fixed monthly payments the app can schedule. */
enum class FixedKind(val label: String, val category: String, val emoji: String, val isSaving: Boolean) {
    LOAN_EMI("Loan EMI", "Loan EMI", "🏦", false),
    RENT("Rent", "Rent", "🏠", false),
    FIXED_DEPOSIT("Fixed Deposit / RD", "Fixed Deposit", "💰", true),
    SIP("SIP / Investment", "Investment", "📈", true),
    INSURANCE("Insurance premium", "Insurance", "🛡️", false),
    SUBSCRIPTION("Subscription", "Subscriptions", "📺", false),
    UTILITY("Utility bill", "Bills & Utilities", "💡", false),
    OTHER("Other fixed payment", "Other", "📌", false)
}

data class Account(
    val id: Long,
    val name: String,
    val openingBalance: Double = 0.0
)

data class Txn(
    val id: Long,
    val type: TxnType,
    val amount: Double,
    val category: String,
    val note: String,
    val accountId: Long,
    val toAccountId: Long? = null,
    val date: LocalDate,
    /** Set when this transaction was created by marking a fixed payment as paid. */
    val fixedId: Long? = null
)

/**
 * A payment that repeats every month on [dayOfMonth]: a loan EMI, rent, a fixed deposit
 * or recurring deposit, a subscription and so on.
 */
data class FixedPayment(
    val id: Long,
    val name: String,
    val kind: FixedKind,
    val lender: String,
    val amount: Double,
    val dayOfMonth: Int,
    val accountId: Long,
    val startMonth: YearMonth,
    /** Number of monthly installments; 0 means it continues until stopped. */
    val totalInstallments: Int,
    /** Months already paid, stored as "yyyy-MM". */
    val paidMonths: Set<String>,
    val active: Boolean = true,
    val notes: String = ""
) {
    val endMonth: YearMonth?
        get() = if (totalInstallments > 0) startMonth.plusMonths(totalInstallments - 1L) else null

    val paidCount: Int get() = paidMonths.size

    val remainingInstallments: Int
        get() = if (totalInstallments > 0) (totalInstallments - paidCount).coerceAtLeast(0) else 0

    fun appliesTo(ym: YearMonth): Boolean {
        if (!active) return false
        if (ym.isBefore(startMonth)) return false
        if (totalInstallments > 0) {
            val index = ChronoUnit.MONTHS.between(startMonth, ym)
            if (index >= totalInstallments) return false
        }
        return true
    }

    fun dueDate(ym: YearMonth): LocalDate = ym.atDay(dayOfMonth.coerceIn(1, ym.lengthOfMonth()))

    fun isPaid(ym: YearMonth): Boolean = paidMonths.contains(ym.toString())
}

data class Settings(
    val currency: String = "₹",
    val monthlyBudget: Double = 0.0,
    /** How a split income is shared across the three accounts, in percent. */
    val splitPercents: List<Int> = listOf(50, 30, 20),
    val remindersEnabled: Boolean = true,
    val remindDaysBefore: Int = 3
)

data class DueItem(
    val fixed: FixedPayment,
    val month: YearMonth,
    val date: LocalDate,
    val paid: Boolean
)

data class AppData(
    val accounts: List<Account>,
    val txns: List<Txn>,
    val fixed: List<FixedPayment>,
    val settings: Settings,
    val rolling: RollingData = RollingData()
) {
    fun account(id: Long?): Account? = accounts.find { it.id == id }

    fun accountName(id: Long?): String = account(id)?.name ?: "—"

    fun balanceOf(accountId: Long): Double {
        val opening = account(accountId)?.openingBalance ?: 0.0
        val movement = txns.sumOf { t ->
            when (t.type) {
                TxnType.INCOME -> if (t.accountId == accountId) t.amount else 0.0
                TxnType.EXPENSE -> if (t.accountId == accountId) -t.amount else 0.0
                TxnType.TRANSFER ->
                    (if (t.toAccountId == accountId) t.amount else 0.0) -
                        (if (t.accountId == accountId) t.amount else 0.0)
            }
        }
        return opening + movement
    }

    val totalBalance: Double get() = accounts.sumOf { balanceOf(it.id) }

    fun monthTxns(ym: YearMonth): List<Txn> = txns.filter { YearMonth.from(it.date) == ym }

    fun spent(ym: YearMonth): Double =
        monthTxns(ym).filter { it.type == TxnType.EXPENSE }.sumOf { it.amount }

    fun earned(ym: YearMonth): Double =
        monthTxns(ym).filter { it.type == TxnType.INCOME }.sumOf { it.amount }

    /** Every scheduled fixed payment falling between [from] and [to], inclusive. */
    fun dueItems(from: LocalDate, to: LocalDate): List<DueItem> {
        val out = mutableListOf<DueItem>()
        var ym = YearMonth.from(from)
        val end = YearMonth.from(to)
        while (!ym.isAfter(end)) {
            for (f in fixed) {
                if (!f.appliesTo(ym)) continue
                val d = f.dueDate(ym)
                if (!d.isBefore(from) && !d.isAfter(to)) {
                    out += DueItem(f, ym, d, f.isPaid(ym))
                }
            }
            ym = ym.plusMonths(1)
        }
        return out.sortedBy { it.date }
    }

    companion object {
        fun default(): AppData = AppData(
            accounts = listOf(
                Account(1, "Main Bank"),
                Account(2, "Savings"),
                Account(3, "Cash / Wallet")
            ),
            txns = emptyList(),
            fixed = emptyList(),
            settings = Settings()
        )
    }
}
