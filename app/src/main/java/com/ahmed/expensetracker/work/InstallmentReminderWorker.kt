package com.ahmed.expensetracker.work

import android.Manifest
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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ahmed.expensetracker.LocaleHelper
import com.ahmed.expensetracker.MainActivity
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.egp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * Daily check: notifies two days before an installment's due date.
 * Due date = firstInstallmentDate + monthsPaid months (for unpaid ones).
 */
class InstallmentReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            // Follow the in-app language choice for notification text.
            val context = LocaleHelper.wrap(applicationContext)
            val today = LocalDate.now()
            val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            // Keep only non-expired notified keys so the set stays small.
            val notified = pruneNotifiedKeys(
                prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty(),
                today
            ).toMutableSet()

            val dueSoon = AppDatabase.get(context).dao().allInstallments()
                .filter { !it.isDone }
                .mapNotNull { installment ->
                    runCatching {
                        installment to LocalDate.parse(installment.firstInstallmentDate)
                            .plusMonths(installment.monthsPaid.toLong())
                    }.getOrNull()
                }
                .filter { (installment, dueDate) ->
                    isInstallmentDueInWindow(dueDate, today) &&
                        reminderKey(installment.id, dueDate) !in notified
                }

            if (dueSoon.isNotEmpty() && hasNotificationPermission(context)) {
                ensureChannel(context)
                val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
                dueSoon.forEach { (installment, dueDate) ->
                    val text = context.getString(
                        R.string.notification_text,
                        installment.itemName, egp(installment.monthlyAmount),
                        dueDate.format(dateFormatter)
                    )
                    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle(context.getString(R.string.notification_title))
                        .setContentText(text)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                        .setContentIntent(openAppIntent(context, installment.id))
                        .setAutoCancel(true)
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .build()
                    // Unique id per installment so reminders don't overwrite each other.
                    NotificationManagerCompat.from(context)
                        .notify(NOTIFICATION_ID_BASE + installment.id.toInt(), notification)
                    notified += reminderKey(installment.id, dueDate)
                }
            }
            prefs.edit().putStringSet(KEY_NOTIFIED, notified).apply()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // Re-creating an existing channel updates its name/description,
        // so the channel follows a language switch too.
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            },
        )
    }

    private fun openAppIntent(context: Context, installmentId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            installmentId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val CHANNEL_ID = "installment_reminders"
        private const val UNIQUE_WORK_NAME = "installment_reminders_daily"
        private const val NOTIFICATION_ID_BASE = 10_000
        private const val PREFS_NAME = "expense_tracker_prefs"
        private const val KEY_NOTIFIED = "notified_installments"
        private const val LOOKAHEAD_DAYS = 2L

        /**
         * True when [dueDate] falls within [today] .. [today + lookaheadDays] inclusive,
         * so a delayed WorkManager run never misses an upcoming installment.
         */
        fun isInstallmentDueInWindow(
            dueDate: LocalDate,
            today: LocalDate,
            lookaheadDays: Long = LOOKAHEAD_DAYS
        ): Boolean = !dueDate.isBefore(today) && !dueDate.isAfter(today.plusDays(lookaheadDays))

        fun reminderKey(installmentId: Long, dueDate: LocalDate): String =
            "$installmentId:$dueDate"

        /** Drops keys whose due date has already passed (before [today]). */
        fun pruneNotifiedKeys(keys: Set<String>, today: LocalDate): Set<String> =
            keys.filterTo(mutableSetOf()) { key ->
                val datePart = key.substringAfter(':', "")
                val parsed = runCatching { LocalDate.parse(datePart) }.getOrNull()
                parsed != null && !parsed.isBefore(today)
            }

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<InstallmentReminderWorker>(
                1, TimeUnit.DAYS,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
