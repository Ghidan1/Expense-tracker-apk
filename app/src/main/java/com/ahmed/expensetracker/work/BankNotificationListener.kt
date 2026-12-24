package com.ahmed.expensetracker.work

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ahmed.expensetracker.AppLanguage
import com.ahmed.expensetracker.LocaleHelper
import com.ahmed.expensetracker.MainActivity
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.data.Expense
import com.ahmed.expensetracker.data.ParsedSms
import com.ahmed.expensetracker.data.PendingTransaction
import com.ahmed.expensetracker.data.Repository
import com.ahmed.expensetracker.data.SmsParser
import com.ahmed.expensetracker.displayAccountName
import com.ahmed.expensetracker.egp
import com.ahmed.expensetracker.widget.ExpenseWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * التقاط تلقائي لإشعارات البنوك ورسايل SMS محليًا 100% على الموبايل (v3.1.0).
 * لا يرسل أي بيانات للإنترنت، ويعمل فقط بعد تفعيل المستخدم وإعطاء صلاحية الإشعارات.
 */
class BankNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val appContext = applicationContext
        if (sbn.packageName == appContext.packageName) return
        if (!isEnabled(appContext)) return
        val notif = sbn.notification ?: return
        // تجاهل الإشعارات المستمرة (موسيقى/مكالمات/نظام) والملخصات المجمّعة
        if ((notif.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notif.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val body = bigText.ifBlank { text }
        val combined = buildNotificationText(title, body)
        if (combined.isBlank()) return

        // تحليل صارم: لازم رقم كارت/حساب (4 أرقام) + مبلغ > 0 عشان مفيش إشعار دردشة عادي يتلقط بالغلط
        val parsed = extractBankNotification(combined) ?: return
        val dedupKey = "${parsed.last4}|${parsed.amount}|${parsed.date}|${parsed.merchant}|${parsed.reference}"
        val now = System.currentTimeMillis()
        val lastSeen = recentKeys[dedupKey]
        if (lastSeen != null && now - lastSeen < DEDUP_WINDOW_MS) return
        recentKeys[dedupKey] = now
        if (recentKeys.size > 64) {
            recentKeys.entries.removeIf { now - it.value > DEDUP_WINDOW_MS }
        }

        CoroutineScope(Dispatchers.IO).launch {
            handleCapturedNotification(appContext, parsed, combined.take(500))
        }
    }

    companion object {
        private const val PREFS = "expense_tracker_prefs"
        private const val KEY_ENABLED = "auto_capture_notifications"
        private const val CHANNEL_ID = "bank_auto_capture"
        private const val NOTIF_ID_BASE = 30_000
        private const val DEDUP_WINDOW_MS = 10 * 60 * 1000L

        const val ACTION_SAVE = "com.ahmed.expensetracker.BANK_NOTIF_SAVE"
        const val ACTION_DISMISS = "com.ahmed.expensetracker.BANK_NOTIF_DISMISS"
        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_ACCOUNT_ID = "account_id"
        const val EXTRA_LAST4 = "last4"
        const val EXTRA_AMOUNT = "amount"
        const val EXTRA_DIRECTION = "direction"
        const val EXTRA_CATEGORY = "category"
        const val EXTRA_MERCHANT = "merchant"
        const val EXTRA_DATE = "date"
        const val EXTRA_TIME = "time"
        const val EXTRA_REF = "reference"
        const val EXTRA_RAW = "raw_sms"

        private val recentKeys = ConcurrentHashMap<String, Long>()

        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)

        fun setEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply()
        }

        /** هل صلاحية قراءة الإشعارات مفعّلة لـ WalletWise في إعدادات النظام؟ */
        fun isPermissionGranted(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val expected = ComponentName(context, BankNotificationListener::class.java).flattenToString()
            return flat.split(':').any { it.equals(expected, ignoreCase = true) || it.contains(context.packageName) }
        }

        fun buildNotificationText(title: String, body: String): String {
            val t = title.trim()
            val b = body.trim()
            return when {
                t.isEmpty() -> b
                b.isEmpty() -> t
                b.contains(t, ignoreCase = true) -> b
                else -> "$t\n$b"
            }
        }

        /** تحليل إشعار وارد: يقبل فقط إشعارات بنكية حقيقية فيها رقم كارت/حساب ومبلغ واضح. */
        fun extractBankNotification(combinedText: String): ParsedSms? {
            if (combinedText.length < 12) return null
            return SmsParser.parse(combinedText)
        }

        private suspend fun handleCapturedNotification(
            appContext: Context,
            parsed: ParsedSms,
            rawText: String
        ) {
            runCatching {
                val dao = AppDatabase.get(appContext).dao()
                val repo = Repository(dao)
                val accounts = dao.accountsList()
                val linked = dao.allLinkedDigits()
                val learned = dao.allMerchantRules().associate { it.merchantKey to it.category }

                val accountId = SmsParser.resolveAccountId(parsed, accounts, rawText, linked)
                val isDup = if (accountId != null) {
                    (parsed.reference.isNotBlank() && dao.countDuplicateByRef(accountId, parsed.reference) > 0) ||
                        dao.countDuplicate(accountId, parsed.amount, parsed.date, parsed.merchant) > 0
                } else {
                    (parsed.reference.isNotBlank() && dao.countDuplicateByRefAny(parsed.reference) > 0) ||
                        dao.countDuplicateAny(parsed.amount, parsed.date, parsed.merchant) > 0
                }
                if (isDup) return@runCatching

                val category = if (parsed.direction == "in") repo.guessIncomeCategory(parsed.merchant)
                else repo.guessCategory(parsed.merchant, learned)
                // حفظ فوري في الوارد عشان لو المستخدم فتح التطبيق من الأيقونة يلاقيها وما تختفيش أبدًا
                if (dao.countPendingByRawSms(rawText) == 0) {
                    dao.insertPending(
                        listOf(
                            PendingTransaction(
                                last4 = parsed.last4,
                                amount = parsed.amount,
                                direction = parsed.direction,
                                category = category,
                                note = parsed.merchant,
                                date = parsed.date,
                                time = parsed.time,
                                reference = parsed.reference,
                                rawSms = rawText,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                    )
                }
                val accountName = accountId?.let { id ->
                    accounts.firstOrNull { it.id == id }?.let { "${displayAccountName(it.name)} ${it.last4}" }
                } ?: "•••• ${parsed.last4}"

                val localized = LocaleHelper.wrap(appContext)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(localized, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
                ) return@runCatching

                ensureChannel(localized)
                val notifId = NOTIF_ID_BASE + (
                    ("${parsed.last4}|${parsed.direction}|${parsed.amount}|${parsed.merchant}|${parsed.reference}").hashCode() and 0x7FFF
                    )
                val signPrefix = if (parsed.direction == "in") "+" else "−"
                val contentText = "$signPrefix${egp(parsed.amount)} · ${parsed.merchant} · $accountName"

                val saveIntent = Intent(localized, BankNotifActionReceiver::class.java).apply {
                    action = ACTION_SAVE
                    putExtra(EXTRA_NOTIF_ID, notifId)
                    putExtra(EXTRA_ACCOUNT_ID, accountId ?: -1L)
                    putExtra(EXTRA_LAST4, parsed.last4)
                    putExtra(EXTRA_AMOUNT, parsed.amount)
                    putExtra(EXTRA_DIRECTION, parsed.direction)
                    putExtra(EXTRA_CATEGORY, category)
                    putExtra(EXTRA_MERCHANT, parsed.merchant)
                    putExtra(EXTRA_DATE, parsed.date)
                    putExtra(EXTRA_TIME, parsed.time)
                    putExtra(EXTRA_REF, parsed.reference)
                    putExtra(EXTRA_RAW, rawText)
                }
                val dismissIntent = Intent(localized, BankNotifActionReceiver::class.java).apply {
                    action = ACTION_DISMISS
                    putExtra(EXTRA_NOTIF_ID, notifId)
                    putExtra(EXTRA_RAW, rawText)
                }
                val openIntent = PendingIntent.getActivity(
                    localized, notifId,
                    Intent(localized, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(EXTRA_RAW, rawText)
                        putExtra(EXTRA_NOTIF_ID, notifId)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val savePending = PendingIntent.getBroadcast(
                    localized, notifId + 1, saveIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val dismissPending = PendingIntent.getBroadcast(
                    localized, notifId + 2, dismissIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(localized, CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(localized.getString(R.string.auto_notif_captured_title))
                    .setContentText(contentText)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
                    .setContentIntent(openIntent)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .addAction(0, localized.getString(R.string.auto_notif_save), savePending)
                    .addAction(0, localized.getString(R.string.auto_notif_dismiss), dismissPending)
                    .build()

                NotificationManagerCompat.from(localized).notify(notifId, notification)
            }
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.auto_notif_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.auto_notif_channel_desc)
                }
            )
        }
    }
}

/** مستقبل أزرار إشعار الالتقاط التلقائي (حفظ ✓ / تجاهل) باستخدام goAsync(). */
class BankNotifActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val notifId = intent.getIntExtra(BankNotificationListener.EXTRA_NOTIF_ID, -1)
        val appContext = context.applicationContext
        if (notifId > 0) {
            NotificationManagerCompat.from(appContext).cancel(notifId)
        }
        if (action != BankNotificationListener.ACTION_SAVE &&
            action != BankNotificationListener.ACTION_DISMISS
        ) return

        val pendingResult = goAsync()
        val raw = intent.getStringExtra(BankNotificationListener.EXTRA_RAW).orEmpty()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    val dao = AppDatabase.get(appContext).dao()
                    if (action == BankNotificationListener.ACTION_DISMISS) {
                        if (raw.isNotBlank()) dao.deletePendingByRawSms(raw)
                        return@runCatching
                    }
                    val accountId = intent.getLongExtra(BankNotificationListener.EXTRA_ACCOUNT_ID, -1L)
                    val amount = intent.getLongExtra(BankNotificationListener.EXTRA_AMOUNT, 0L)
                    val direction = intent.getStringExtra(BankNotificationListener.EXTRA_DIRECTION) ?: "out"
                    val category = intent.getStringExtra(BankNotificationListener.EXTRA_CATEGORY) ?: "أخرى"
                    val merchant = intent.getStringExtra(BankNotificationListener.EXTRA_MERCHANT).orEmpty()
                    val date = intent.getStringExtra(BankNotificationListener.EXTRA_DATE).orEmpty()
                    val time = intent.getStringExtra(BankNotificationListener.EXTRA_TIME).orEmpty()
                    val ref = intent.getStringExtra(BankNotificationListener.EXTRA_REF).orEmpty()
                    if (amount <= 0L) return@runCatching

                    if (accountId > 0L) {
                        val isDup = (ref.isNotBlank() && dao.countDuplicateByRef(accountId, ref) > 0) ||
                            dao.countDuplicate(accountId, amount, date, merchant) > 0
                        if (!isDup) {
                            dao.insertExpense(
                                Expense(
                                    accountId = accountId,
                                    amount = amount,
                                    direction = direction,
                                    category = category,
                                    note = merchant,
                                    date = date,
                                    time = time,
                                    reference = ref,
                                    rawSms = raw
                                )
                            )
                        }
                        if (raw.isNotBlank()) dao.deletePendingByRawSms(raw)
                    }
                    ExpenseWidgetUpdater.updateAll(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
