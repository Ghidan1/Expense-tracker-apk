package com.ahmed.expensetracker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.data.Repository
import com.ahmed.expensetracker.ui.CairoFont
import com.ahmed.expensetracker.ui.ExpenseTrackerApp
import com.ahmed.expensetracker.ui.ExpenseTrackerViewModel
import com.ahmed.expensetracker.ui.Green
import com.ahmed.expensetracker.ui.GreenBright
import com.ahmed.expensetracker.ui.PrivacyState
import com.ahmed.expensetracker.work.BackupWorker
import com.ahmed.expensetracker.work.InstallmentReminderWorker
import com.ahmed.expensetracker.work.StatementReminder

class MainActivity : FragmentActivity() {

    private val openAdd = mutableStateOf(false)
    private val sharedText = mutableStateOf<String?>(null)
    private val locked = mutableStateOf(false)
    private var viewModel: ExpenseTrackerViewModel? = null
    private var promptActive = false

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
        // إخفاء الأرصدة عند الفتح لو مفعّل
        if (savedInstanceState == null && prefs.getBoolean("hide_balances_on_launch", false)) {
            PrivacyState.hideAmounts = true
        }
        // قفل بالبصمة لو مفعّل ومش مجرد إعادة إنشاء لتبديل اللغة
        if (savedInstanceState == null && prefs.getBoolean("biometric_lock", false)) {
            locked.value = true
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
        viewModel = vm

        setContent {
            Surface {
                Box(Modifier.fillMaxSize()) {
                    ExpenseTrackerApp(
                        vm,
                        openAddInitially = openAdd.value,
                        sharedText = sharedText.value,
                        onSharedTextConsumed = { sharedText.value = null }
                    )
                    if (locked.value) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF0D120E))
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = GreenBright,
                                modifier = Modifier.size(72.dp)
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "WalletWise",
                                color = GreenBright,
                                fontFamily = CairoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.biometric_prompt_subtitle),
                                color = Color(0xFFE8EDE9).copy(alpha = 0.8f),
                                fontFamily = CairoFont,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(24.dp))
                            Button(
                                onClick = { promptBiometricUnlock() },
                                colors = ButtonDefaults.buttonColors(containerColor = Green)
                            ) {
                                Text(
                                    text = stringResource(R.string.biometric_unlock_button),
                                    fontFamily = CairoFont,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel?.refreshToday()
        if (locked.value && !promptActive) {
            promptBiometricUnlock()
        }
    }

    override fun onStop() {
        super.onStop()
        val prefs = getSharedPreferences("expense_tracker_prefs", Context.MODE_PRIVATE)
        if (!isChangingConfigurations && prefs.getBoolean("biometric_lock", false)) {
            locked.value = true
        }
    }

    private fun promptBiometricUnlock() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            // Device lock was removed in system settings; don't lock the user out.
            locked.value = false
            return
        }
        promptActive = true
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    promptActive = false
                    locked.value = false
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    promptActive = false
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.biometric_prompt_title))
            .setSubtitle(getString(R.string.biometric_prompt_subtitle))
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (wantsAdd(intent)) openAdd.value = true
        sharedTextOf(intent)?.let { sharedText.value = it }
    }

    /** نص مشارك من تطبيق الرسايل (ACTION_SEND) أو إشعار بنك مُلتقط — بيفتح "إضافة من رسالة" جاهز. */
    private fun sharedTextOf(intent: Intent?): String? {
        val captured = intent?.getStringExtra(com.ahmed.expensetracker.work.BankNotificationListener.EXTRA_RAW)
            ?.takeIf { it.isNotBlank() }
        if (captured != null) return captured
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null
        return intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
    }

    /** اختصار اللانشر بيبعت extra نصي "true" (مش boolean). */
    private fun wantsAdd(intent: Intent?): Boolean =
        intent?.getStringExtra("open_add") == "true" ||
            intent?.getBooleanExtra("open_add", false) == true
}
