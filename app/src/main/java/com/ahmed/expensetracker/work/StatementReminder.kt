package com.ahmed.expensetracker.work

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ahmed.expensetracker.LocaleHelper
import com.ahmed.expensetracker.MainActivity
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.data.StatementCycle
import com.ahmed.expensetracker.data.StatementPayment
import com.ahmed.expensetracker.egp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * تنبيه دورة كشف حساب الكريديت: يوم التأكيد (يوم المرتب، 28 افتراضيًا)
 * بيسأل "دفعت كشف [الشهر]؟" بزرين أيوه دفعت / لسه، ولو لسه بيتكرر
 * يوم 10 و14 من شهر الاستحقاق قبل آخر ميعاد دفع (15).
 *
 * منبه واحد بس في المرة (أقرب تنبيه لأي حساب كريديت) وبيتجدول من جديد
 * بعد كل تنبيه/دوسة/فتح تطبيق/إعادة تشغيل — كله محلي على الموبايل.
 */
object StatementReminder {
    private const val CHANNEL_ID = "statement_reminders"
    private const val NOTIFICATION_ID = 20_000
    private const val ALARM_REQUEST = 20_001
    private val REMINDER_TIME: LocalTime = LocalTime.of(10, 0)

    const val ACTION_FIRE = "com.ahmed.expensetracker.STATEMENT_FIRE"
    const val ACTION_PAID = "com.ahmed.expensetracker.STATEMENT_PAID"
    const val ACTION_LATER = "com.ahmed.expensetracker.STATEMENT_LATER"
    const val EXTRA_ACCOUNT_ID = "account_id"
    const val EXTRA_STATEMENT_MONTH = "statement_month"

    /**
     * جدولة أقرب تنبيه كشف جاي. [after] اختياري: تجاهل تنبيهات اليوم ده
     * وقبله (بيستخدم بعد دوسة "لسه" عشان التنبيه ما يرجعش في نفس اليوم).
     */
    fun schedule(context: Context, after: LocalDate? = null) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            scheduleNow(appContext, after)
        }
    }

    internal suspend fun scheduleNow(appContext: Context, after: LocalDate? = null) {
        runCatching {
            val dao = AppDatabase.get(appContext).dao()
            val today = LocalDate.now()
            val from = if (after != null && !after.isBefore(today)) after.plusDays(1) else today
            var best: Triple<LocalDate, Long, String>? = null
            for (account in dao.accountsList().filter { it.isCredit }) {
                val paid = dao.statementPaymentsForAccount(account.id)
                    .map { it.statementMonth }.toSet()
                val next = StatementCycle.nextReminder(from, account.statementConfig, paid)
                    ?: continue
                val candidate = Triple(next.first, account.id, next.second.key)
                if (best == null || candidate.first.isBefore(best!!.first)) best = candidate
            }
            val alarmManager =
                appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                    ?: return@runCatching
            val pending = alarmPendingIntent(appContext, best?.second ?: -1L, best?.third ?: "")
            if (best == null) {
                alarmManager.cancel(pending)
                return@runCatching
            }
            val triggerAt = best.first.atTime(REMINDER_TIME)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            // لو ميعاد النهاردة عدى، يطلع على طول بدل ما يستنى بكرة
            val whenMs = maxOf(triggerAt, System.currentTimeMillis() + 5_000L)
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, whenMs, pending
                )
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pending)
            }
        }
    }

    private fun alarmPendingIntent(
        context: Context, accountId: Long, statementMonth: String
    ): PendingIntent {
        val intent = Intent(context, StatementReminderReceiver::class.java).apply {
            action = ACTION_FIRE
            putExtra(EXTRA_ACCOUNT_ID, accountId)
            putExtra(EXTRA_STATEMENT_MONTH, statementMonth)
        }
        return PendingIntent.getBroadcast(
            context, ALARM_REQUEST, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionPendingIntent(
        context: Context, action: String, accountId: Long, statementMonth: String
    ): PendingIntent {
        val intent = Intent(context, StatementReminderReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_ACCOUNT_ID, accountId)
            putExtra(EXTRA_STATEMENT_MONTH, statementMonth)
        }
        return PendingIntent.getBroadcast(
            context, NOTIFICATION_ID + action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** إظهار تنبيه الكشف — بيتحقق الأول إنه لسه مش مدفوع وبيحسب مبلغه الحالي. */
    fun showNotification(context: Context, accountId: Long, statementMonth: String) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            showNotificationNow(appContext, accountId, statementMonth)
        }
    }

    internal suspend fun showNotificationNow(
        appContext: Context, accountId: Long, statementMonth: String
    ) {
        runCatching {
            val dao = AppDatabase.get(appContext).dao()
            val account = dao.accountById(accountId)
            if (account == null || !account.isCredit) {
                scheduleNow(appContext); return@runCatching
            }
            val paid = dao.statementPaymentsForAccount(accountId)
                .any { it.statementMonth == statementMonth }
            if (paid) {
                scheduleNow(appContext); return@runCatching
            }
            val ym = runCatching { YearMonth.parse(statementMonth) }.getOrNull()
            if (ym == null) {
                scheduleNow(appContext); return@runCatching
            }
            val period = StatementCycle.periodFor(ym, account.statementConfig)
            val totals = dao.rangeTotalsList(
                accountId, period.start.toString(), period.end.toString()
            )
            val amount = (totals.outTotal - totals.inTotal).coerceAtLeast(0L)

            val localized = LocaleHelper.wrap(appContext)
            if (!hasNotificationPermission(localized)) {
                scheduleNow(appContext, after = LocalDate.now()); return@runCatching
            }
            ensureChannel(localized)
            val arabic = LocaleHelper.resolveLanguage(appContext) ==
                com.ahmed.expensetracker.AppLanguage.ARABIC
            val monthName = ym.month.getDisplayName(
                TextStyle.FULL, if (arabic) Locale("ar") else Locale.ENGLISH
            )
            val title = localized.getString(R.string.statement_notif_title, monthName)
            val text = localized.getString(
                R.string.statement_notif_text, egp(amount),
                period.dueDate.dayOfMonth,
                period.dueDate.month.getDisplayName(
                    TextStyle.FULL, if (arabic) Locale("ar") else Locale.ENGLISH
                )
            )
            val openIntent = PendingIntent.getActivity(
                localized, NOTIFICATION_ID,
                Intent(localized, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(localized, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .addAction(
                    0, localized.getString(R.string.statement_paid_yes),
                    actionPendingIntent(localized, ACTION_PAID, accountId, statementMonth)
                )
                .addAction(
                    0, localized.getString(R.string.statement_not_yet),
                    actionPendingIntent(localized, ACTION_LATER, accountId, statementMonth)
                )
                .build()
            NotificationManagerCompat.from(localized).notify(NOTIFICATION_ID, notification)
            // جدولة اللي بعده من دلوقتي (تكرار 10/14 أو كشف الشهر الجاي)
            scheduleNow(appContext, after = LocalDate.now())
        }
    }

    /** دوسة "أيوه دفعت" من التنبيه: تعليم الكشف مدفوع من غير فتح التطبيق. */
    fun markPaidFromNotification(context: Context, accountId: Long, statementMonth: String) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            markPaidFromNotificationNow(appContext, accountId, statementMonth)
        }
    }

    internal suspend fun markPaidFromNotificationNow(
        appContext: Context, accountId: Long, statementMonth: String
    ) {
        NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
        runCatching {
            val dao = AppDatabase.get(appContext).dao()
            val account = dao.accountById(accountId)
            val ym = runCatching { YearMonth.parse(statementMonth) }.getOrNull()
            var amount = 0L
            if (account != null && ym != null) {
                val period = StatementCycle.periodFor(ym, account.statementConfig)
                val totals = dao.rangeTotalsList(
                    accountId, period.start.toString(), period.end.toString()
                )
                amount = (totals.outTotal - totals.inTotal).coerceAtLeast(0L)
            }
            dao.insertStatementPayment(
                StatementPayment(
                    accountId = accountId, statementMonth = statementMonth,
                    amount = amount, paidDate = LocalDate.now().toString(),
                    createdAt = System.currentTimeMillis()
                )
            )
        }
        scheduleNow(appContext)
    }

    fun dismissAndReschedule(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            dismissAndRescheduleNow(appContext)
        }
    }

    internal suspend fun dismissAndRescheduleNow(appContext: Context) {
        NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_ID)
        scheduleNow(appContext, after = LocalDate.now())
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.statement_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.statement_channel_desc) }
        )
    }
}

/** مستقبل منبهات/دوسات تنبيه الكشف + إعادة الجدولة بعد إعادة التشغيل. */
class StatementReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != StatementReminder.ACTION_FIRE &&
            action != StatementReminder.ACTION_PAID &&
            action != StatementReminder.ACTION_LATER
        ) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val accountId = intent.getLongExtra(StatementReminder.EXTRA_ACCOUNT_ID, -1L)
        val statementMonth = intent.getStringExtra(StatementReminder.EXTRA_STATEMENT_MONTH) ?: ""
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    Intent.ACTION_BOOT_COMPLETED -> StatementReminder.scheduleNow(appContext)
                    StatementReminder.ACTION_FIRE -> StatementReminder.showNotificationNow(
                        appContext, accountId, statementMonth
                    )
                    StatementReminder.ACTION_PAID -> StatementReminder.markPaidFromNotificationNow(
                        appContext, accountId, statementMonth
                    )
                    StatementReminder.ACTION_LATER -> StatementReminder.dismissAndRescheduleNow(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
