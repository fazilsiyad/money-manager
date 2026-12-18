package com.fazilsiyad.moneymanager.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/** Converts all app data to and from JSON. Used for local storage and for backups. */
object JsonCodec {

    fun encode(d: AppData): JSONObject {
        val root = JSONObject()
        root.put("version", 1)

        val accounts = JSONArray()
        d.accounts.forEach { a ->
            accounts.put(
                JSONObject()
                    .put("id", a.id)
                    .put("name", a.name)
                    .put("opening", a.openingBalance)
            )
        }
        root.put("accounts", accounts)

        val txns = JSONArray()
        d.txns.forEach { t ->
            val o = JSONObject()
                .put("id", t.id)
                .put("type", t.type.name)
                .put("amount", t.amount)
                .put("category", t.category)
                .put("note", t.note)
                .put("account", t.accountId)
                .put("date", t.date.toEpochDay())
            t.toAccountId?.let { o.put("to", it) }
            t.fixedId?.let { o.put("fixed", it) }
            txns.put(o)
        }
        root.put("txns", txns)

        val fixed = JSONArray()
        d.fixed.forEach { f ->
            val paid = JSONArray()
            f.paidMonths.sorted().forEach { paid.put(it) }
            fixed.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("kind", f.kind.name)
                    .put("lender", f.lender)
                    .put("amount", f.amount)
                    .put("day", f.dayOfMonth)
                    .put("account", f.accountId)
                    .put("start", f.startMonth.toString())
                    .put("total", f.totalInstallments)
                    .put("paid", paid)
                    .put("active", f.active)
                    .put("notes", f.notes)
            )
        }
        root.put("fixed", fixed)

        val s = d.settings
        val split = JSONArray()
        s.splitPercents.forEach { split.put(it) }
        root.put(
            "settings",
            JSONObject()
                .put("currency", s.currency)
                .put("budget", s.monthlyBudget)
                .put("split", split)
                .put("reminders", s.remindersEnabled)
                .put("remindDays", s.remindDaysBefore)
        )
        return root
    }

    fun decode(o: JSONObject): AppData {
        val accounts = o.optJSONArray("accounts").objects().map {
            Account(
                id = it.getLong("id"),
                name = it.optString("name", "Account"),
                openingBalance = it.optDouble("opening", 0.0)
            )
        }

        val txns = o.optJSONArray("txns").objects().map {
            Txn(
                id = it.getLong("id"),
                type = enumOr(it.optString("type"), TxnType.EXPENSE),
                amount = it.optDouble("amount", 0.0),
                category = it.optString("category", "Other"),
                note = it.optString("note", ""),
                accountId = it.optLong("account"),
                toAccountId = if (it.has("to") && !it.isNull("to")) it.getLong("to") else null,
                date = LocalDate.ofEpochDay(it.optLong("date")),
                fixedId = if (it.has("fixed") && !it.isNull("fixed")) it.getLong("fixed") else null
            )
        }

        val fixed = o.optJSONArray("fixed").objects().map {
            FixedPayment(
                id = it.getLong("id"),
                name = it.optString("name", "Payment"),
                kind = enumOr(it.optString("kind"), FixedKind.OTHER),
                lender = it.optString("lender", ""),
                amount = it.optDouble("amount", 0.0),
                dayOfMonth = it.optInt("day", 1),
                accountId = it.optLong("account"),
                startMonth = runCatching { YearMonth.parse(it.optString("start")) }
                    .getOrElse { YearMonth.now() },
                totalInstallments = it.optInt("total", 0),
                paidMonths = it.optJSONArray("paid").strings().toSet(),
                active = it.optBoolean("active", true),
                notes = it.optString("notes", "")
            )
        }

        val so = o.optJSONObject("settings") ?: JSONObject()
        val splitArr = so.optJSONArray("split")
        val split = if (splitArr != null && splitArr.length() == 3) {
            (0 until 3).map { splitArr.optInt(it) }
        } else {
            listOf(50, 30, 20)
        }
        val settings = Settings(
            currency = so.optString("currency", "₹"),
            monthlyBudget = so.optDouble("budget", 0.0),
            splitPercents = split,
            remindersEnabled = so.optBoolean("reminders", true),
            remindDaysBefore = so.optInt("remindDays", 3)
        )

        return AppData(
            accounts = accounts.ifEmpty { AppData.default().accounts },
            txns = txns,
            fixed = fixed,
            settings = settings
        )
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { optString(it) }

    private inline fun <reified T : Enum<T>> enumOr(name: String, default: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(default)
}
