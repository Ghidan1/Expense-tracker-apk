package com.ahmed.expensetracker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.data.Repository
import com.ahmed.expensetracker.ui.ExpenseTrackerApp
import com.ahmed.expensetracker.ui.ExpenseTrackerViewModel
import com.ahmed.expensetracker.work.BackupWorker
import com.ahmed.expensetracker.work.InstallmentReminderWorker
import com.ahmed.expensetracker.work.StatementReminder

class MainActivity : ComponentActivity() {

    private val openAdd = mutableStateOf(false)
    private val sharedText = mutableStateOf<String?>(null)

    /** Applies the in-app language (Arabic/English) to all resources + layout direction. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Persist the resolved default language on first launch so it never
        // flips later (existing installs stay Arabic; fresh installs follow
        // the device language). Must happen before the database is created.
        if (LocaleHelper.savedLanguage(this) == null) {
            LocaleHelper.setLanguage(this, LocaleHelper.resolveLanguage(this))
        }
        LocaleHelper.updateShortcut(this)
        openAdd.value = wantsAdd(intent)
        sharedText.value = sharedTextOf(intent)

        // نسخ احتياطي أسبوعي تلقائي لذاكرة التطبيق الداخلية
        BackupWorker.schedule(this)
        // تنبيهات الأقساط لو مفعّلة من قبل
        val prefs = getSharedPreferences("expense_tracker_prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("installment_reminders", false)) {
            InstallmentReminderWorker.schedule(this)
        }
        // تنبيه دورة كشف الكريديت (يوم 28 + تكرار 10/14 لو لسه ما اتدفعش)
        StatementReminder.schedule(this)

        val db = AppDatabase.get(this)
        val repo = Repository(db.dao())
        val vm = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ExpenseTrackerViewModel(repo) as T
        })[ExpenseTrackerViewModel::class.java]

        setContent {
            Surface {
                ExpenseTrackerApp(
                    vm,
                    openAddInitially = openAdd.value,
                    sharedText = sharedText.value,
                    onSharedTextConsumed = { sharedText.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (wantsAdd(intent)) openAdd.value = true
        sharedTextOf(intent)?.let { sharedText.value = it }
    }

    /** نص مشارك من تطبيق الرسايل (ACTION_SEND) — بيفتح "إضافة من رسالة" جاهز. */
    private fun sharedTextOf(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null
        return intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
    }

    /** اختصار اللانشر بيبعت extra نصي "true" (مش boolean). */
    private fun wantsAdd(intent: Intent?): Boolean =
        intent?.getStringExtra("open_add") == "true" ||
            intent?.getBooleanExtra("open_add", false) == true
}
