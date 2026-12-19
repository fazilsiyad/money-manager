package com.fazilsiyad.moneymanager.data

import android.content.Context
import com.fazilsiyad.moneymanager.util.Fmt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * Single source of truth for the app. Everything is kept in memory as [AppData] and
 * saved to a JSON file in the app's private storage on the phone after every change.
 * Nothing leaves the device.
 */
class Repository private constructor(private val file: File) {

    private val writer = Executors.newSingleThreadExecutor()
    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()
    private val ids = AtomicLong(maxOf(System.currentTimeMillis(), maxId(_data.value) + 1))

    fun newId(): Long = ids.incrementAndGet()

    private fun load(): AppData {
        if (!file.exists()) return AppData.default()
        return try {
            JsonCodec.decode(JSONObject(file.readText()))
        } catch (e: Exception) {
            // Keep the unreadable file so nothing is lost, then start fresh.
            file.copyTo(File(file.parentFile, file.name + ".corrupt"), overwrite = true)
            AppData.default()
        }
    }

    private fun maxId(d: AppData): Long =
        (d.txns.map { it.id } + d.fixed.map { it.id } + d.accounts.map { it.id } + d.rolling.credits.map { it.id })
            .maxOrNull() ?: 0L

    @Synchronized
    fun update(block: (AppData) -> AppData) {
        val current = _data.value
        val next = block(current)
        if (next === current) return
        _data.value = next
        val json = JsonCodec.encode(next).toString()
        writer.execute {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(file)) {
                file.writeText(json)
                tmp.delete()
            }
        }
    }

    // ---- Transactions ----

    fun addTxn(
        type: TxnType,
        amount: Double,
        category: String,
        note: String,
        accountId: Long,
        toAccountId: Long?,
        date: LocalDate
    ) = update { d ->
        d.copy(txns = d.txns + Txn(newId(), type, amount, category, note, accountId, toAccountId, date))
    }

    /** Adds one income, shared across all accounts by the split percentages in settings. */
    fun addSplitIncome(amount: Double, category: String, note: String, date: LocalDate) = update { d ->
        val pcts = d.settings.splitPercents
        var remaining = amount
        val parts = d.accounts.mapIndexed { i, a ->
            val pct = pcts.getOrElse(i) { 0 }
            val share = if (i == d.accounts.lastIndex) {
                remaining
            } else {
                Math.round(amount * pct / 100.0 * 100) / 100.0
            }
            remaining -= share
            val label = if (note.isBlank()) "Split $pct%" else "$note ($pct%)"
            Txn(newId(), TxnType.INCOME, share, category, label, a.id, null, date)
        }.filter { it.amount > 0.0 }
        d.copy(txns = d.txns + parts)
    }

    fun saveTxn(t: Txn) = update { d -> d.copy(txns = d.txns.map { if (it.id == t.id) t else it }) }

    fun deleteTxn(id: Long) = update { d ->
        val t = d.txns.find { it.id == id } ?: return@update d
        val fixed = if (t.fixedId != null) {
            val month = YearMonth.from(t.date).toString()
            d.fixed.map { f -> if (f.id == t.fixedId) f.copy(paidMonths = f.paidMonths - month) else f }
        } else {
            d.fixed
        }
        d.copy(txns = d.txns.filterNot { it.id == id }, fixed = fixed)
    }

    // ---- Fixed payments (EMIs, rent, FDs...) ----

    fun saveFixed(f: FixedPayment) = update { d ->
        if (d.fixed.any { it.id == f.id }) {
            d.copy(fixed = d.fixed.map { if (it.id == f.id) f else it })
        } else {
            d.copy(fixed = d.fixed + f.copy(id = newId()))
        }
    }

    fun deleteFixed(id: Long) = update { d ->
        d.copy(
            fixed = d.fixed.filterNot { it.id == id },
            txns = d.txns.map { if (it.fixedId == id) it.copy(fixedId = null) else it }
        )
    }

    /**
     * Marks a month's installment as paid (adding a matching expense on its due date)
     * or as unpaid (removing that expense).
     */
    fun setPaid(fixedId: Long, ym: YearMonth, paid: Boolean) = update { d ->
        val f = d.fixed.find { it.id == fixedId } ?: return@update d
        if (paid == f.isPaid(ym)) return@update d
        if (paid) {
            val t = Txn(
                id = newId(),
                type = TxnType.EXPENSE,
                amount = f.amount,
                category = f.kind.category,
                note = f.name,
                accountId = f.accountId,
                date = f.dueDate(ym),
                fixedId = f.id
            )
            d.copy(
                txns = d.txns + t,
                fixed = d.fixed.map { if (it.id == fixedId) it.copy(paidMonths = it.paidMonths + ym.toString()) else it }
            )
        } else {
            d.copy(
                txns = d.txns.filterNot { it.fixedId == fixedId && YearMonth.from(it.date) == ym },
                fixed = d.fixed.map { if (it.id == fixedId) it.copy(paidMonths = it.paidMonths - ym.toString()) else it }
            )
        }
    }

    // ---- Rolling capital (PIN-locked tab) ----

    fun saveRolling(r: RollingData) = update { it.copy(rolling = r) }

    /** Records a weekly credit; optionally also adds it as income to one of the accounts. */
    fun addRollingCredit(amount: Double, date: LocalDate, note: String, alsoIncomeTo: Long?) = update { d ->
        val credit = RollingCredit(newId(), date, amount, note)
        val txns = if (alsoIncomeTo != null) {
            d.txns + Txn(
                newId(), TxnType.INCOME, amount, "Business",
                note.ifBlank { "Rolling weekly credit" }, alsoIncomeTo, null, date
            )
        } else {
            d.txns
        }
        d.copy(rolling = d.rolling.copy(credits = d.rolling.credits + credit), txns = txns)
    }

    fun saveRollingCredit(c: RollingCredit) = update { d ->
        d.copy(rolling = d.rolling.copy(credits = d.rolling.credits.map { if (it.id == c.id) c else it }))
    }

    fun deleteRollingCredit(id: Long) = update { d ->
        d.copy(rolling = d.rolling.copy(credits = d.rolling.credits.filterNot { it.id == id }))
    }

    fun clearRolling() = update { it.copy(rolling = RollingData()) }

    // ---- Settings and accounts ----

    fun saveSettings(s: Settings) = update { it.copy(settings = s) }

    fun saveAccounts(list: List<Account>) = update { it.copy(accounts = list) }

    fun clearAll() = update { AppData.default() }

    // ---- Backup and export ----

    fun exportJson(): String = JsonCodec.encode(_data.value).toString(2)

    fun importJson(text: String): Boolean = try {
        val d = JsonCodec.decode(JSONObject(text))
        ids.set(maxOf(ids.get(), maxId(d) + 1))
        update { d }
        true
    } catch (e: Exception) {
        false
    }

    fun exportCsv(): String {
        val d = _data.value
        val sb = StringBuilder("Date,Type,Category,Purpose,Account,To Account,Amount\n")
        d.txns.sortedBy { it.date }.forEach { t ->
            val row = listOf(
                t.date.toString(),
                t.type.label,
                t.category,
                t.note,
                d.accountName(t.accountId),
                if (t.toAccountId != null) d.accountName(t.toAccountId) else "",
                Fmt.plain(t.amount)
            )
            sb.append(row.joinToString(",") { csv(it) }).append('\n')
        }
        return sb.toString()
    }

    private fun csv(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    companion object {
        @Volatile
        private var instance: Repository? = null

        fun get(context: Context): Repository = instance ?: synchronized(this) {
            instance ?: Repository(File(context.applicationContext.filesDir, "money_data.json"))
                .also { instance = it }
        }
    }
}
