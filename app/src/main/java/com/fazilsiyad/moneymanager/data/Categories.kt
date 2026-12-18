package com.fazilsiyad.moneymanager.data

object Categories {
    val expense: List<Pair<String, String>> = listOf(
        "Food & Dining" to "🍔",
        "Groceries" to "🛒",
        "Fuel" to "⛽",
        "Transport" to "🚕",
        "Shopping" to "🛍️",
        "Bills & Utilities" to "💡",
        "Mobile & Internet" to "📱",
        "Rent" to "🏠",
        "Loan EMI" to "🏦",
        "Fixed Deposit" to "💰",
        "Investment" to "📈",
        "Insurance" to "🛡️",
        "Subscriptions" to "📺",
        "Health & Medical" to "💊",
        "Education" to "🎓",
        "Entertainment" to "🎬",
        "Travel" to "✈️",
        "Personal Care" to "💇",
        "Gifts & Donations" to "🎁",
        "Family" to "👪",
        "Other" to "📦"
    )

    val income: List<Pair<String, String>> = listOf(
        "Salary" to "💼",
        "Business" to "🏪",
        "Freelance" to "💻",
        "Interest" to "🏛️",
        "Refund" to "↩️",
        "Gift Received" to "🎁",
        "Rental Income" to "🏘️",
        "Other Income" to "💵"
    )

    val expenseNames: List<String> = expense.map { it.first }
    val incomeNames: List<String> = income.map { it.first }

    private val emojiByName: Map<String, String> = (expense + income).toMap()

    fun emoji(name: String): String = emojiByName[name] ?: "💸"

    fun emoji(t: Txn): String = if (t.type == TxnType.TRANSFER) "🔁" else emoji(t.category)
}
