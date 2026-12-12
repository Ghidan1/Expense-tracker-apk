package com.ahmed.expensetracker.ui

import android.content.Context
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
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
    // مصدر واحد للبيانات — جامع واحد في الأب، والأقسام بتاخدها باراميتر بدل ما كل قسم يجمع لوحده.
    val accounts by vm.accounts.collectAsState()
    val selectedId by vm.selectedAccountId.collectAsState()
    val selected = accounts.firstOrNull { it.id == selectedId } ?: accounts.firstOrNull()
    val tab by vm.homeTab.collectAsState()
    val expenses by vm.expenses.collectAsState()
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
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    // تحديث الويدجت مع أي تغيير في الإجماليات أو الأقساط
    LaunchedEffect(totals, creditInstallments) {
        runCatching { ExpenseWidgetUpdater.updateAll(context) }
    }
    val overview by vm.overview.collectAsState()
    val filtered by vm.filteredMovements.collectAsState()
    val today = LocalDate.now()
    // عناصر دخلت قبل كده — عشان حركة الدخول متتكررش مع السكرول.
    val seenKeys = remember { mutableSetOf<Any>() }

    var showAdd by remember(openAddInitially) { mutableStateOf(openAddInitially) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var deletingExpense by remember { mutableStateOf<Expense?>(null) }
    var showSms by remember { mutableStateOf(false) }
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
    var showExportImport by remember { mutableStateOf(false) }

    androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = if (dark) darkScheme() else lightScheme(),
            typography = MaterialTheme.typography.copy(
                bodyLarge = MaterialTheme.typography.bodyLarge.copy(fontFamily = CairoFont),
                bodyMedium = MaterialTheme.typography.bodyMedium.copy(fontFamily = CairoFont),
                bodySmall = MaterialTheme.typography.bodySmall.copy(fontFamily = CairoFont),
                titleLarge = MaterialTheme.typography.titleLarge.copy(fontFamily = CairoFont),
                titleMedium = MaterialTheme.typography.titleMedium.copy(fontFamily = CairoFont),
                labelLarge = MaterialTheme.typography.labelLarge.copy(fontFamily = CairoFont)
            )
        ) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                // الفتح بالزرار بس عشان سحب الحذف على الحركات ميتلخبطش مع سحب الدرج؛
                // وهو مفتوح، السحب/الضغط برا بيقفله عادي.
                gesturesEnabled = drawerState.isOpen,
                drawerContent = {
                    AccountDrawerContent(
                        accounts = accounts,
                        selectedId = selectedId,
                        totals = totals,
                        onSelect = { account ->
                            vm.selectAccount(account.id)
                            scope.launch { drawerState.close() }
                        },
                        onAddAccount = {
                            scope.launch { drawerState.close() }
                            showAddAccount = true
                        },
                        onEditAccount = { account ->
                            scope.launch { drawerState.close() }
                            editingAccount = account
                        },
                        onDeleteAccount = { account ->
                            scope.launch { drawerState.close() }
                            deletingAccount = account
                        }
                    )
                }
            ) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = { editingExpense = null; showAdd = true },
                        containerColor = Green, contentColor = Color.White
                    ) { Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Add, contentDescription = null); Text("إضافة حركة", fontWeight = FontWeight.Bold)
                    } }
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp)
                ) {
                    // Header: زرار الحسابات + العنوان + ملخص الحساب المختار + تبديل الثيم
                    item(key = "header") {
                        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Default.Menu, contentDescription = "الحسابات")
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("WalletWise", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                                    Text(arabicDate(today), color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                                }
                                OutlinedButton(onClick = {
                                    val nd = !dark
                                    vm.setDarkTheme(nd)
                                    prefs.edit().putBoolean("dark_theme", nd).apply()
                                }) { Text(if (dark) "☀ فاتح" else "🌙 داكن") }
                            }
                            selected?.let { acc ->
                                val accTotals = totals[acc.id] ?: AccountTotals(0L, 0L)
                                val accent = accountAccent(acc)
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 10.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable { scope.launch { drawerState.open() } }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(12.dp).clip(androidx.compose.foundation.shape.CircleShape).background(accent)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(accountDisplayName(acc), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                        Text(
                                            "•••• ${acc.last4}" + if (acc.isCredit) " · اتصرف" else " · الباقي",
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                            fontSize = 12.sp
                                        )
                                    }
                                    AnimatedAmount(
                                        value = if (acc.isCredit) accTotals.out else accTotals.remaining(acc.openingBalance),
                                        fontSize = 22.sp,
                                        color = accent
                                    )
                                }
                            }
                        }
                    }
                    item(key = "smart-sms") {
                        Button(
                            onClick = { smsInitialText = ""; showSms = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Green),
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                        ) {
                            Text("📩 إضافة من رسالة", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                    // تبويبات
                    item(key = "tabs") {
                        Row(Modifier.padding(top = 8.dp)) {
                            Chip("المصاريف والحركات", tab == HomeTab.EXPENSES) { vm.setHomeTab(HomeTab.EXPENSES) }
                            if (selected?.isCredit == true) {
                                Chip("الأقساط", tab == HomeTab.INSTALLMENTS) { vm.setHomeTab(HomeTab.INSTALLMENTS) }
                            }
                        }
                    }
                    if (tab == HomeTab.INSTALLMENTS && selected?.isCredit == true) {
                        item(key = "installments") { InstallmentsSection(installments, vm, seenKeys, selected) }
                    } else {
                        selected?.let { acc ->
                            val accTotals = totals[acc.id] ?: AccountTotals(0L, 0L)
                            item(key = "balance") { BalanceStrip(acc, accTotals, onEditBalance = { showBalance = true }) }
                            forecast?.let { f ->
                                item(key = "forecast") { InstallmentForecastCard(f) }
                            }
                            item(key = "reminders") { ReminderToggle() }
                            item(key = "overview") { OverviewSection(overview) }
                            item(key = "budgets") { BudgetsSection(vm, budgets, categorySpend, usedCats) }
                            item(key = "subscriptions") { SubscriptionsSection(vm, subscriptions, suggestions) }
                            item(key = "compare") { CompareSection(vm) }
                            item(key = "movements-head") {
                                MovementsHeader(
                                    vm = vm, usedCats = usedCats,
                                    totalOut = filtered.totalOut, totalIn = filtered.totalIn,
                                    onSms = { smsInitialText = ""; showSms = true },
                                    onExportImport = { showExportImport = true }
                                )
                            }
                            if (filtered.rows.isEmpty()) {
                                item(key = "movements-empty") {
                                    AppCard { Text("مفيش حركات مطابقة — جرّب تغيّر البحث أو الفلاتر، أو ضيف أول حركة من زر +.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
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
                                    contentType = { row -> if (row is MovementRow.Header) "header" else "row" }
                                ) { row ->
                                    when (row) {
                                        is MovementRow.Header -> Text(
                                            "${dayHeading(row.date)} — صرف ${egp(row.out)} · دخل ${egp(row.inn)}",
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
                                                        message = "اتحذفت الحركة",
                                                        actionLabel = "تراجع",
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
            if (showExportImport) ExportImportDialog(vm) { showExportImport = false }
            deletingExpense?.let { e ->
                AlertDialog(
                    onDismissRequest = { deletingExpense = null },
                    title = { Text("حذف الحركة؟") },
                    text = { Text("هتحذف \"${e.note.ifBlank { e.category }}\" بقيمة ${egp(e.amount)} — ومش هتقدر ترجّعها.") },
                    confirmButton = { TextButton(onClick = { vm.deleteExpense(e); deletingExpense = null }) { Text("حذف", color = Red) } },
                    dismissButton = { TextButton(onClick = { deletingExpense = null }) { Text("تراجع") } }
                )
            }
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
                Text("تنبيه قبل القسط بيومين", fontWeight = FontWeight.Bold)
                Text(
                    "إشعار قبل ميعاد كل قسط بيومين عشان متتفاجئش",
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
