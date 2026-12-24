package com.ahmed.expensetracker.ui

import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.ui.res.stringResource
import com.ahmed.expensetracker.AppLanguage
import com.ahmed.expensetracker.LocaleHelper
import com.ahmed.expensetracker.Update
import com.ahmed.expensetracker.displayCategory
import com.ahmed.expensetracker.displayNote

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.expensetracker.R
import com.ahmed.expensetracker.data.Account
import com.ahmed.expensetracker.data.Budget
import com.ahmed.expensetracker.data.Expense
import com.ahmed.expensetracker.data.Installment
import com.ahmed.expensetracker.data.MonthSummary
import com.ahmed.expensetracker.data.SeedData
import com.ahmed.expensetracker.data.SmsImportResult
import com.ahmed.expensetracker.data.Subscription
import com.ahmed.expensetracker.data.SubscriptionSuggestion
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.launch

import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.runtime.rememberCoroutineScope
import com.ahmed.expensetracker.data.parseMoneyToPiasters
import com.ahmed.expensetracker.data.piastersToInput
import com.ahmed.expensetracker.widget.ExpenseWidgetUpdater
import com.ahmed.expensetracker.work.InstallmentReminderWorker
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlin.math.roundToLong

@Composable
fun ExpenseTrackerApp(
    vm: ExpenseTrackerViewModel,
    openAddInitially: Boolean = false,
    sharedText: String? = null,
    onSharedTextConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("expense_tracker_prefs", Context.MODE_PRIVATE) }
    val dark by vm.isDarkTheme.collectAsState()
    LaunchedEffect(Unit) {
        vm.setDarkTheme(prefs.getBoolean("dark_theme", false))
    }
    // اللغة الحالية (عربي/إنجليزي) — التبديل بيحفظ ويعيد إنشاء الشاشة فورًا
    val language = remember { LocaleHelper.resolveLanguage(context) }
    val scope = rememberCoroutineScope()
    fun changeLanguage(newLanguage: String) {
        if (newLanguage == language) return
        LocaleHelper.setLanguage(context, newLanguage)
        LocaleHelper.updateShortcut(context)
        scope.launch { runCatching { ExpenseWidgetUpdater.updateAll(context) } }
        (context as? android.app.Activity)?.recreate()
    }
    // مصدر واحد للبيانات — جامع واحد في الأب، والأقسام بتاخدها باراميتر بدل ما كل قسم يجمع لوحده.
    val accounts by vm.accounts.collectAsState()
    val selectedId by vm.selectedAccountId.collectAsState()
    val selected = accounts.firstOrNull { it.id == selectedId } ?: accounts.firstOrNull()
    val tab by vm.homeTab.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val subscriptions by vm.subscriptions.collectAsState()
    val installments by vm.installments.collectAsState()
    val suggestions by vm.suggestions.collectAsState()
    val totals by vm.accountTotals.collectAsState()
    val forecast by vm.installmentForecast.collectAsState()
    val creditInstallments by vm.creditInstallments.collectAsState()
    val usedCats by vm.usedCategories.collectAsState()
    val categorySpend by vm.categorySpendThisMonth.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    // تحديث الويدجت مع أي تغيير في الإجماليات أو الأقساط
    LaunchedEffect(totals, creditInstallments) {
        runCatching { ExpenseWidgetUpdater.updateAll(context) }
    }
    val overview by vm.overview.collectAsState()
    val creditStatement by vm.creditStatement.collectAsState()
    val filtered by vm.filteredMovements.collectAsState()
    val today by vm.today.collectAsState()
    // عناصر دخلت قبل كده — عشان حركة الدخول متتكررش مع السكرول.
    val seenKeys = remember { mutableSetOf<Any>() }

    var showAdd by remember(openAddInitially) { mutableStateOf(openAddInitially) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var deletingExpense by remember { mutableStateOf<Expense?>(null) }
    var showSms by remember { mutableStateOf(false) }
    var showPendingInbox by remember { mutableStateOf(false) }
    val pendingCount by vm.pendingCount.collectAsState()
    var smsInitialText by remember { mutableStateOf("") }
    var showAddAccount by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var deletingAccount by remember { mutableStateOf<Account?>(null) }
    // نص مشارك من تطبيق الرسايل: افتح "إضافة من رسالة" جاهز بالمعاينة
    LaunchedEffect(sharedText) {
        if (!sharedText.isNullOrBlank()) {
            smsInitialText = sharedText
            showSms = true
            onSharedTextConsumed()
        }
    }
    var showBalance by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }
    var showExportImport by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var biometricLock by remember { mutableStateOf(prefs.getBoolean("biometric_lock", false)) }
    var hideOnLaunch by remember { mutableStateOf(prefs.getBoolean("hide_balances_on_launch", false)) }
    val biometricAvailable = remember {
        val authenticators = androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
            androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
            androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
        androidx.biometric.BiometricManager.from(context).canAuthenticate(authenticators) ==
            androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
    }
    val merchantRules by vm.merchantRules.collectAsState()
    val linkedDigits by vm.linkedDigits.collectAsState()
    val expenses by vm.expenses.collectAsState()
    val netWorth by vm.netWorthSummary.collectAsState()
    val savingsGoals by vm.savingsGoals.collectAsState()
    val debts by vm.debts.collectAsState()
    var autoNotifCapture by remember {
        mutableStateOf(com.ahmed.expensetracker.work.BankNotificationListener.isEnabled(context))
    }
    var showAccountPicker by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    val transferDoneMsg = stringResource(R.string.transfer_done)
    val csvShareTitle = stringResource(R.string.export_csv_share_title)
    // بحث وتصفية الحركات: مرفوعة هنا عشان زرار باك يقفلها قبل ما يغير التبويب
    var filtersExpanded by remember { mutableStateOf(false) }
    var themeId by remember { mutableStateOf(prefs.getString("wallet_theme", WalletThemes[0].id) ?: WalletThemes[0].id) }
    val walletTheme = walletTheme(themeId)
    var autoUpdate by remember { mutableStateOf(Update.isAutoUpdateEnabled(context)) }
    var updateRelease by remember { mutableStateOf<Update.Release?>(null) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var downloadingUpdate by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf(0) }
    val checkingMsg = stringResource(R.string.checking_update)
    val upToDateMsg = stringResource(R.string.up_to_date)
    val checkFailedMsg = stringResource(R.string.update_check_failed)
    val downloadFailedMsg = stringResource(R.string.update_download_failed)
    fun checkForUpdate(manual: Boolean) {
        if (manual) updateMessage = checkingMsg
        scope.launch {
            when (val result = Update.check(context)) {
                is Update.CheckResult.Available -> {
                    updateRelease = result.release
                    updateMessage = null
                }
                Update.CheckResult.UpToDate -> if (manual) updateMessage = upToDateMsg
                Update.CheckResult.Failed -> if (manual) updateMessage = checkFailedMsg
            }
        }
    }
    LaunchedEffect(Unit) {
        if (autoUpdate) checkForUpdate(manual = false)
    }

    // اتجاه الواجهة حسب اللغة: عربي RTL، إنجليزي LTR — الدرج والتبويبات والسحب بيقلبوا معاه
    val layoutDirection =
        if (language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr
    val movementDeletedMsg = stringResource(R.string.movement_deleted)
    val undoLabel = stringResource(R.string.undo)

    val effectiveTab =
        if (tab == HomeTab.INSTALLMENTS && selected?.isCredit != true)
            HomeTab.OVERVIEW else tab

    // ---------- زرار باك / إيماءة الرجوع ----------
    BackHandler(enabled = fabExpanded) { fabExpanded = false }
    BackHandler(enabled = !fabExpanded && showSettings) { showSettings = false }
    BackHandler(
        enabled = !fabExpanded && !showSettings &&
            effectiveTab == HomeTab.MOVEMENTS && filtersExpanded
    ) { filtersExpanded = false }
    BackHandler(
        enabled = !fabExpanded && !showSettings &&
            effectiveTab != HomeTab.OVERVIEW &&
            !(effectiveTab == HomeTab.MOVEMENTS && filtersExpanded)
    ) { vm.setHomeTab(HomeTab.OVERVIEW) }

    androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = if (dark) darkScheme(walletTheme) else lightScheme(walletTheme),
            typography = MaterialTheme.typography.copy(
                bodyLarge = MaterialTheme.typography.bodyLarge.copy(fontFamily = CairoFont),
                bodyMedium = MaterialTheme.typography.bodyMedium.copy(fontFamily = CairoFont),
                bodySmall = MaterialTheme.typography.bodySmall.copy(fontFamily = CairoFont),
                titleLarge = MaterialTheme.typography.titleLarge.copy(fontFamily = CairoFont),
                titleMedium = MaterialTheme.typography.titleMedium.copy(fontFamily = CairoFont),
                labelLarge = MaterialTheme.typography.labelLarge.copy(fontFamily = CairoFont)
            )
        ) {
            val navTabs = listOf(
                Triple(HomeTab.OVERVIEW, R.string.tab_my_accounts, Icons.Default.CreditCard),
                Triple(HomeTab.BUDGETS_SUBS, R.string.tab_insights, Icons.Default.PieChart),
                Triple(HomeTab.GOALS, R.string.tab_goals, Icons.Default.TrackChanges)
            )
            val activeBottomTab = when (effectiveTab) {
                HomeTab.BUDGETS_SUBS -> HomeTab.BUDGETS_SUBS
                HomeTab.GOALS -> HomeTab.GOALS
                else -> HomeTab.OVERVIEW
            }
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navTabs.forEach { (homeTab, labelRes, icon) ->
                            NavigationBarItem(
                                selected = activeBottomTab == homeTab,
                                onClick = {
                                    fabExpanded = false
                                    vm.setHomeTab(homeTab)
                                },
                                icon = { Icon(icon, contentDescription = stringResource(labelRes)) },
                                label = { Text(stringResource(labelRes), fontSize = 12.sp, maxLines = 1) }
                            )
                        }
                    }
                },
                floatingActionButton = {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(
                            visible = fabExpanded,
                            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                            exit = fadeOut(tween(150)) + shrinkVertically(tween(160))
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (accounts.size >= 2) {
                                    ExtendedFloatingActionButton(
                                        onClick = { fabExpanded = false; showTransfer = true },
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        icon = { Icon(Icons.Default.SwapHoriz, contentDescription = null) },
                                        text = { Text(stringResource(R.string.transfer_title), fontSize = 13.sp) }
                                    )
                                }
                                ExtendedFloatingActionButton(
                                    onClick = { fabExpanded = false; smsInitialText = ""; showSms = true },
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    icon = { Icon(Icons.Default.Sms, contentDescription = null) },
                                    text = { Text(stringResource(R.string.add_from_message), fontSize = 13.sp) }
                                )
                                ExtendedFloatingActionButton(
                                    onClick = { fabExpanded = false; editingExpense = null; showAdd = true },
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                    text = { Text(stringResource(R.string.add_movement), fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                                )
                            }
                        }
                        FloatingActionButton(
                            onClick = { fabExpanded = !fabExpanded },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Icon(
                                imageVector = if (fabExpanded) Icons.Default.Close else Icons.Default.Add,
                                contentDescription = stringResource(R.string.add_movement)
                            )
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                Column(Modifier.fillMaxSize()) {
                    // ---------- هيدر هادي وبسيط: زر اختيار الحساب + العين + الإعدادات (v3.1.1) ----------
                    Row(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AccountSelectorPill(
                            account = selected,
                            onClick = { showAccountPicker = true }
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { PrivacyState.hideAmounts = !PrivacyState.hideAmounts }) {
                            Icon(
                                imageVector = if (PrivacyState.hideAmounts) Icons.Default.VisibilityOff
                                else Icons.Default.Visibility,
                                contentDescription = stringResource(
                                    if (PrivacyState.hideAmounts) R.string.privacy_toggle_show
                                    else R.string.privacy_toggle_hide
                                ),
                                tint = if (PrivacyState.hideAmounts) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings)
                            )
                        }
                    }
                    // ---------- محتوى التبويب ----------
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        val acc = selected
                        if (acc == null) {
                            Box(Modifier.padding(16.dp)) {
                                AppCard {
                                    Text(
                                        stringResource(R.string.overview_loading),
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        } else when (effectiveTab) {
                            // 1) حساباتي: كارت الرصيد الهادي + آخر الحركات (بدون لاج)
                            HomeTab.OVERVIEW -> LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp)
                            ) {
                                item(key = "calm-balance") {
                                    val accTotals = totals[acc.id] ?: AccountTotals(0L, 0L)
                                    CalmBalanceCard(
                                        acc = acc,
                                        totals = accTotals,
                                        monthIn = overview?.monthIn ?: 0L,
                                        monthOut = overview?.monthOut ?: 0L,
                                        creditStatement = if (acc.isCredit) creditStatement else null,
                                        onEditBalance = { showBalance = true }
                                    )
                                }
                                if (pendingCount > 0) {
                                    item(key = "pending-alert") {
                                        OutlinedButton(
                                            onClick = { showPendingInbox = true },
                                            modifier = Modifier.fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                "⚠️ " + stringResource(
                                                    R.string.needs_sorting_count, pendingCount
                                                ),
                                                fontWeight = FontWeight.Bold, maxLines = 1, color = Amber
                                            )
                                        }
                                    }
                                }
                                // دنيا الكريديت: الأقساط النشطة + تنبيه الكشف لو مستحق
                                if (acc.isCredit) {
                                    val activeInsts = installments.filter { !it.isDone }
                                    val monthlyInstTotal = activeInsts.sumOf { it.monthlyAmount }
                                    item(key = "credit-installments-pill") {
                                        Card(
                                            modifier = Modifier.fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 6.dp)
                                                .clickable { vm.setHomeTab(HomeTab.INSTALLMENTS) },
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "📅 " + stringResource(
                                                        R.string.active_installments_pill,
                                                        activeInsts.size,
                                                        egp(monthlyInstTotal)
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                    val statement = creditStatement
                                    if (statement != null && !statement.issuedPaid && statement.issuedAmount > 0L) {
                                        item(key = "credit-statement") {
                                            Box(Modifier.padding(horizontal = 20.dp)) {
                                                CreditStatementCard(
                                                    acc = acc,
                                                    statement = statement,
                                                    onMarkPaid = {
                                                        vm.markStatementPaid(
                                                            acc.id, statement.issued.key,
                                                            statement.issuedAmount
                                                        )
                                                        com.ahmed.expensetracker.work
                                                            .StatementReminder.schedule(context)
                                                    },
                                                    onUndoPaid = {
                                                        vm.unmarkStatementPaid(acc.id, statement.issued.key)
                                                        com.ahmed.expensetracker.work
                                                            .StatementReminder.schedule(context)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                // آخر الحركات للكارت المختار + زر عرض الكل
                                item(key = "recent-header") {
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .padding(horizontal = 20.dp)
                                            .padding(top = 14.dp, bottom = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            stringResource(R.string.recent_movements),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 17.sp
                                        )
                                        TextButton(onClick = { vm.setHomeTab(HomeTab.MOVEMENTS) }) {
                                            Text(
                                                stringResource(R.string.see_all),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                val recent = expenses.take(5)
                                if (recent.isEmpty()) {
                                    item(key = "recent-empty") {
                                        Box(Modifier.padding(horizontal = 20.dp)) {
                                            AppCard {
                                                Text(
                                                    stringResource(R.string.no_matching_movements),
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(recent, key = { "recent:${it.id}" }) { expense ->
                                        Box(Modifier.padding(horizontal = 20.dp)) {
                                            MovementRowCard(
                                                e = expense,
                                                seenKeys = seenKeys,
                                                onEdit = { editingExpense = it },
                                                onDelete = { deletingExpense = it },
                                                onSwipeDelete = { e ->
                                                    vm.deleteExpense(e)
                                                    scope.launch {
                                                        val result = snackbarHostState.showSnackbar(
                                                            message = movementDeletedMsg,
                                                            actionLabel = undoLabel,
                                                            withDismissAction = true
                                                        )
                                                        if (result == SnackbarResult.ActionPerformed) {
                                                            vm.restoreExpense(e)
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // 2) شاشة كل الحركات (تفتح من "عرض الكل" أو الضغط على تصنيف في الرسم الدائري)
                            HomeTab.MOVEMENTS -> Column(Modifier.fillMaxSize()) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { vm.setHomeTab(HomeTab.OVERVIEW) }) {
                                        Text("‹ " + stringResource(R.string.back), fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        accountDisplayName(acc),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                                val movementsListState = rememberLazyListState()
                                LaunchedEffect(movementsListState) {
                                    var prevIndex = 0
                                    var prevOffset = 0
                                    snapshotFlow {
                                        movementsListState.firstVisibleItemIndex to
                                            movementsListState.firstVisibleItemScrollOffset
                                    }.collect { (index, offset) ->
                                        val scrolledDown = index > prevIndex ||
                                            (index == prevIndex && offset > prevOffset + 24)
                                        if (scrolledDown && movementsListState.isScrollInProgress) {
                                            filtersExpanded = false
                                        }
                                        prevIndex = index
                                        prevOffset = offset
                                    }
                                }
                                Column(Modifier.padding(horizontal = 16.dp)) {
                                    MovementsHeader(
                                        vm = vm, usedCats = usedCats,
                                        totalOut = filtered.totalOut, totalIn = filtered.totalIn,
                                        onSms = { smsInitialText = ""; showSms = true },
                                        onExportImport = { showExportImport = true },
                                        filtersExpanded = filtersExpanded,
                                        onToggleFilters = { filtersExpanded = !filtersExpanded }
                                    )
                                }
                                LazyColumn(
                                    state = movementsListState,
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 92.dp)
                                ) {
                                    if (filtered.rows.isEmpty()) {
                                        item(key = "movements-empty") {
                                            AppCard {
                                                Text(
                                                    stringResource(R.string.no_matching_movements),
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                                )
                                            }
                                        }
                                    } else {
                                        items(
                                            items = filtered.rows,
                                            key = { row ->
                                                when (row) {
                                                    is MovementRow.Header -> "h:${row.date}"
                                                    is MovementRow.Item -> "e:${row.expense.id}"
                                                }
                                            },
                                            contentType = { row ->
                                                if (row is MovementRow.Header) "header" else "row"
                                            }
                                        ) { row ->
                                            when (row) {
                                                is MovementRow.Header -> Text(
                                                    stringResource(
                                                        R.string.day_totals,
                                                        dayHeading(row.date), egp(row.out), egp(row.inn)
                                                    ),
                                                    fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                                )
                                                is MovementRow.Item -> MovementRowCard(
                                                    e = row.expense,
                                                    seenKeys = seenKeys,
                                                    modifier = Modifier.animateItem(),
                                                    onEdit = { editingExpense = it },
                                                    onDelete = { deletingExpense = it },
                                                    onSwipeDelete = { e ->
                                                        vm.deleteExpense(e)
                                                        scope.launch {
                                                            val result = snackbarHostState.showSnackbar(
                                                                message = movementDeletedMsg,
                                                                actionLabel = undoLabel,
                                                                withDismissAction = true
                                                            )
                                                            if (result == SnackbarResult.ActionPerformed) {
                                                                vm.restoreExpense(e)
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3) التحليل: الرسم الدائري + الرسوم البيانية + الميزانيات والاشتراكات + المقارنة
                            HomeTab.BUDGETS_SUBS -> LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 92.dp)
                            ) {
                                item(key = "insights-overview") {
                                    OverviewSection(
                                        data = overview,
                                        onCategoryClick = { cat -> vm.openCategoryMovements(cat) }
                                    )
                                }
                                item(key = "budgets") {
                                    BudgetsSection(vm, budgets, categorySpend, usedCats)
                                }
                                item(key = "subscriptions") {
                                    SubscriptionsSection(vm, subscriptions, suggestions)
                                }
                                forecast?.let { f ->
                                    item(key = "forecast") { InstallmentForecastCard(f) }
                                }
                                item(key = "reminders") { ReminderToggle() }
                                item(key = "compare") { CompareSection(vm) }
                            }

                            // 4) الأهداف: صافي كل الحسابات + أهداف الادخار + ليّا وعليّا
                            HomeTab.GOALS -> LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 92.dp)
                            ) {
                                item(key = "goals-networth") {
                                    NetWorthHeroCard(
                                        summary = netWorth,
                                        accounts = accounts,
                                        totals = totals,
                                        onSelectAccount = { picked ->
                                            vm.selectAccount(picked.id)
                                        }
                                    )
                                }
                                item(key = "goals-debts") {
                                    GoalsAndDebtsSection(
                                        goals = savingsGoals,
                                        debts = debts,
                                        selectedAccount = acc,
                                        onAddGoal = { n, t, s, i -> vm.addSavingsGoal(n, t, s, i) },
                                        onContributeGoal = { id, d -> vm.contributeToGoal(id, d) },
                                        onDeleteGoal = { vm.deleteSavingsGoal(it) },
                                        onAddDebt = { p, a, k, n -> vm.addDebt(p, a, k, n) },
                                        onSettleDebt = { d, a -> vm.settleDebt(d, a) },
                                        onDeleteDebt = { vm.deleteDebt(it) }
                                    )
                                }
                            }

                            // 5) الأقساط (تفتح من كارت الكريديت مباشرة)
                            HomeTab.INSTALLMENTS -> Column(Modifier.fillMaxSize()) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { vm.setHomeTab(HomeTab.OVERVIEW) }) {
                                        Text("‹ " + stringResource(R.string.back), fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        stringResource(R.string.tab_installments),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }
                                LazyColumn(
                                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 92.dp)
                                ) {
                                    item(key = "installments") {
                                        InstallmentsSection(installments, vm, seenKeys, acc)
                                    }
                                }
                            }
                        }
                    }
                }
                if (fabExpanded) {
                    Box(
                        Modifier.fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { fabExpanded = false }
                    )
                }
                }
            }
            if (showAdd || editingExpense != null) {
                // usedCats من SQL distinct categories
                AddEditExpenseDialog(vm = vm, existing = editingExpense, accounts = accounts, selectedId = selectedId, usedCats = usedCats) {
                    showAdd = false; editingExpense = null
                }
            }
            if (showSms) SmartSmsDialog(vm, accounts, smsInitialText) {
                showSms = false; smsInitialText = ""
            }
            if (showPendingInbox) PendingInboxDialog(vm, accounts) {
                showPendingInbox = false
            }
            if (showAddAccount) AccountFormDialog(vm, existing = null) { showAddAccount = false }
            editingAccount?.let { acc ->
                AccountFormDialog(vm, existing = acc) { editingAccount = null }
            }
            deletingAccount?.let { acc ->
                DeleteAccountDialog(vm, acc, accounts.size) { deletingAccount = null }
            }
            if (showBalance && selected != null && !selected.isCredit) {
                BalanceDialog(account = selected, vm = vm) { showBalance = false }
            }
            if (showAccountPicker) {
                AccountPickerSheet(
                    accounts = accounts,
                    selectedId = selectedId,
                    totals = totals,
                    onDismiss = { showAccountPicker = false },
                    onSelect = { picked ->
                        showAccountPicker = false
                        vm.selectAccountKeepingTab(picked.id)
                    },
                    onAddAccount = {
                        showAccountPicker = false
                        showAddAccount = true
                    },
                    onEditAccount = { acc ->
                        showAccountPicker = false
                        editingAccount = acc
                    },
                    onDeleteAccount = { acc ->
                        showAccountPicker = false
                        deletingAccount = acc
                    }
                )
            }
            if (showSettings) {
                SettingsSheet(
                    onDismiss = { showSettings = false },
                    language = language,
                    onLanguageChange = { newLanguage ->
                        showSettings = false
                        changeLanguage(newLanguage)
                    },
                    dark = dark,
                    onToggleDark = {
                        val nd = !dark
                        vm.setDarkTheme(nd)
                        prefs.edit().putBoolean("dark_theme", nd).apply()
                    },
                    themeId = themeId,
                    onThemeChange = { newTheme ->
                        themeId = newTheme
                        prefs.edit().putString("wallet_theme", newTheme).apply()
                    },
                    biometricLock = biometricLock,
                    biometricAvailable = biometricAvailable,
                    onBiometricLockChange = { enabled ->
                        biometricLock = enabled
                        prefs.edit().putBoolean("biometric_lock", enabled).apply()
                    },
                    hideOnLaunch = hideOnLaunch,
                    onHideOnLaunchChange = { enabled ->
                        hideOnLaunch = enabled
                        prefs.edit().putBoolean("hide_balances_on_launch", enabled).apply()
                        if (enabled) PrivacyState.hideAmounts = true
                    },
                    autoNotifCapture = autoNotifCapture,
                    autoNotifPermissionGranted = com.ahmed.expensetracker.work.BankNotificationListener.isPermissionGranted(context),
                    onAutoNotifCaptureChange = { enabled ->
                        autoNotifCapture = enabled
                        com.ahmed.expensetracker.work.BankNotificationListener.setEnabled(context, enabled)
                        if (enabled && !com.ahmed.expensetracker.work.BankNotificationListener.isPermissionGranted(context)) {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    },
                    autoUpdate = autoUpdate,
                    onAutoUpdateChange = { enabled ->
                        autoUpdate = enabled
                        Update.setAutoUpdateEnabled(context, enabled)
                    },
                    onOpenWebpage = {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                Uri.parse(Update.WEBPAGE_URL)
                            )
                        )
                    },
                    onCheckUpdate = { checkForUpdate(manual = true) },
                    updateMessage = updateMessage,
                    statementAccount = selected?.takeIf { it.isCredit },
                    onStatementSettingsChange = { updated ->
                        vm.editAccount(updated) {
                            com.ahmed.expensetracker.work.StatementReminder.schedule(context)
                        }
                    },
                    onExportImport = {
                        showSettings = false
                        showExportImport = true
                    },
                    onExportCsv = {
                        vm.exportCsv(accountId = null) { csv ->
                            runCatching {
                                val dir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
                                val file = java.io.File(dir, "WalletWise-${LocalDate.now()}.csv")
                                file.writeText(csv)
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context, "com.ahmed.expensetracker.files", file
                                )
                                val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(android.content.Intent.createChooser(share, csvShareTitle))
                            }
                        }
                    },
                    onRestoreBackupJson = { json, onDone ->
                        vm.importJsonText(json, onDone)
                    },
                    accounts = accounts,
                    merchantRules = merchantRules,
                    linkedDigits = linkedDigits,
                    onDeleteRule = { vm.deleteMerchantRule(it) },
                    onDeleteLinkedDigit = { vm.deleteLinkedDigit(it) }
                )
            }
            if (showTransfer) {
                TransferDialog(
                    accounts = accounts,
                    defaultFromId = selectedId,
                    onDismiss = { showTransfer = false },
                    onConfirm = { from, to, amount, note ->
                        vm.transferBetweenAccounts(from, to, amount, note = note) {
                            showTransfer = false
                            scope.launch { snackbarHostState.showSnackbar(transferDoneMsg) }
                        }
                    }
                )
            }
            if (showExportImport) ExportImportDialog(vm) { showExportImport = false }
            updateRelease?.let { release ->
                AlertDialog(
                    onDismissRequest = { if (!downloadingUpdate) updateRelease = null },
                    title = { Text(stringResource(R.string.update_available_title)) },
                    text = {
                        Column {
                            Text(stringResource(R.string.update_available_body, release.version))
                            if (downloadingUpdate) {
                                Spacer(Modifier.height(14.dp))
                                LinearProgressIndicator(
                                    progress = { updateProgress / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(stringResource(R.string.downloading_update, updateProgress))
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = !downloadingUpdate,
                            onClick = {
                                downloadingUpdate = true
                                updateProgress = 0
                                scope.launch {
                                    val ok = Update.downloadAndInstall(context, release) { progress ->
                                        updateProgress = progress
                                    }
                                    downloadingUpdate = false
                                    if (ok) updateRelease = null else updateMessage = downloadFailedMsg
                                }
                            }
                        ) { Text(stringResource(R.string.download_update)) }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !downloadingUpdate,
                            onClick = { updateRelease = null }
                        ) { Text(stringResource(R.string.later)) }
                    }
                )
            }
            deletingExpense?.let { e ->
                AlertDialog(
                    onDismissRequest = { deletingExpense = null },
                    title = { Text(stringResource(R.string.delete_movement_title)) },
                    text = {
                        Text(
                            stringResource(
                                R.string.delete_movement_body,
                                if (e.note.isBlank()) displayCategory(e.category)
                                else displayNote(e.note),
                                egp(e.amount)
                            )
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { vm.deleteExpense(e); deletingExpense = null }) {
                            Text(stringResource(R.string.delete), color = Red)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { deletingExpense = null }) {
                            Text(stringResource(R.string.back))
                        }
                    }
                )
            }
        }
    }
}

// ---------- تنبيه الأقساط ----------

/**
 * مفتاح تنبيه الأقساط: صلاحية الإشعارات بتتطلب بس أول ما يفعّله،
 * والتطبيق شغال بالكامل لو رفضها.
 */
@Composable
fun ReminderToggle() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("expense_tracker_prefs", Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("installment_reminders", false)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            enabled = true
            prefs.edit().putBoolean("installment_reminders", true).apply()
            InstallmentReminderWorker.schedule(context)
        }
    }
    AppCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.reminder_title), fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.reminder_desc),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { want ->
                    if (want) {
                        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context, Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        if (needsPermission) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            enabled = true
                            prefs.edit().putBoolean("installment_reminders", true).apply()
                            InstallmentReminderWorker.schedule(context)
                        }
                    } else {
                        enabled = false
                        prefs.edit().putBoolean("installment_reminders", false).apply()
                        InstallmentReminderWorker.cancel(context)
                    }
                }
            )
        }
    }
}
