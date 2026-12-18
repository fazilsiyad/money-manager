package com.fazilsiyad.moneymanager.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.fazilsiyad.moneymanager.MainActivity
import com.fazilsiyad.moneymanager.R
import com.fazilsiyad.moneymanager.data.Repository
import com.fazilsiyad.moneymanager.util.Fmt
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** Runs in the background a few times a day to warn about EMIs, rent and FDs coming due. */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        Reminders.checkAndNotify(applicationContext)
        return Result.success()
    }
}

object Reminders {
    private const val CHANNEL_ID = "payment_reminders"
    private const val WORK_NAME = "payment_reminder_check"
    private const val NOTIFICATION_ID = 1001

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Payment reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts before your EMIs, rent and deposits are debited"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun schedule(context: Context) {
        val request = PeriodicWorkRequest.Builder(ReminderWorker::class.java, 6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Shows one notification listing unpaid payments that are overdue or due soon.
     * Normally fires at most once a day; [force] shows it right away (used by "Test reminder").
     * Returns the number of payments listed.
     */
    @SuppressLint("MissingPermission")
    fun checkAndNotify(context: Context, force: Boolean = false): Int {
        val data = Repository.get(context).data.value
        val settings = data.settings
        if (!settings.remindersEnabled && !force) return 0
        if (!hasPermission(context)) return 0

        val today = LocalDate.now()
        val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        if (!force && prefs.getString("last_notified", null) == today.toString()) return 0

        val due = data.dueItems(today.minusMonths(1), today.plusDays(settings.remindDaysBefore.toLong()))
            .filter { !it.paid }

        createChannel(context)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        if (due.isEmpty()) {
            if (!force) return 0
            builder.setContentTitle("No payments due")
                .setContentText("Nothing is due in the next ${settings.remindDaysBefore} days.")
        } else {
            val lines = due.map {
                "${it.fixed.name}: ${Fmt.money(it.fixed.amount, settings.currency)} · " +
                    Fmt.dueLabel(it.date, today)
            }
            val title = if (due.size == 1) {
                "${due[0].fixed.kind.label} · ${Fmt.dueLabel(due[0].date, today)}"
            } else {
                "${due.size} payments need attention"
            }
            val style = NotificationCompat.InboxStyle()
            lines.take(6).forEach { style.addLine(it) }
            builder.setContentTitle(title).setContentText(lines.first()).setStyle(style)
        }

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
        if (due.isNotEmpty()) prefs.edit().putString("last_notified", today.toString()).apply()
        return due.size
    }
}
