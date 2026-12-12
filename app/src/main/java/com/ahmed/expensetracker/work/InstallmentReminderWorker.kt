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
import com.ahmed.expensetracker.ui.egp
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
            val targetDate = LocalDate.now().plusDays(2)
            val dueSoon = AppDatabase.get(context).dao().allInstallments()
                .filter { !it.isDone }
                .mapNotNull { installment ->
                    runCatching {
                        installment to LocalDate.parse(installment.firstInstallmentDate)
                            .plusMonths(installment.monthsPaid.toLong())
                    }.getOrNull()
                }
                .filter { it.second == targetDate }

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
                }
            }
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
