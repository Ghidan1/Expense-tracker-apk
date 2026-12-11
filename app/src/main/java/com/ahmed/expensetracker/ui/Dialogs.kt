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
import androidx.compose.material3.MaterialTheme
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseDialog(vm: ExpenseTrackerViewModel, existing: Expense?, accounts: List<Account>, selectedId: Long, usedCats: List<String>, onClose: () -> Unit) {
    var accountId by remember { mutableStateOf(existing?.accountId ?: selectedId) }
    var direction by remember { mutableStateOf(existing?.direction ?: "out") }
    var amount by remember { mutableStateOf(existing?.amount?.let { piastersToInput(it) } ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "") }
    var customCat by remember { mutableStateOf("") }
    var showCustomCat by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var date by remember { mutableStateOf(parseDate(existing?.date ?: LocalDate.now().toString())) }
    var error by remember { mutableStateOf<String?>(null) }
    val presets = if (direction == "out") expenseCategories else incomeCategories
    val chips = remember(direction, usedCats) { (presets + usedCats).distinct() }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (existing != null) "تعديل الحركة" else "حركة جديدة") },
        text = {
            Column {
                Text("الحساب:", fontWeight = FontWeight.Bold)
                FlowRow {
                    accounts.forEach { acc ->
                        Chip("${acc.name} •••• ${acc.last4}", accountId == acc.id) { accountId = acc.id }
                    }
                }
                Row(Modifier.padding(vertical = 4.dp)) {
                    Chip("مصروف", direction == "out") { direction = "out"; category = "" }
                    Chip("دخل", direction == "in") { direction = "in"; category = "" }
                }
                OutlinedTextField(
                    value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("المبلغ (ج.م)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("التصنيف:", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                FlowRow {
                    chips.forEach { Chip(it, category == it) { category = it; showCustomCat = false } }
                    Chip("+ تصنيف جديد", showCustomCat) { showCustomCat = true; category = "" }
                }
                if (showCustomCat) {
                    OutlinedTextField(customCat, { customCat = it }, label = { Text("اسم التصنيف الجديد") }, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(note, { note = it }, label = { Text("الوصف / التاجر (اختياري)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                DateField("التاريخ", date, maxToday = true) { date = it }
                error?.let { Text(it, color = Red, fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = parseMoneyToPiasters(amount)
                val cat = if (showCustomCat) customCat.trim() else category.trim()
                when {
                    a == null || a <= 0 -> error = "اكتب مبلغ صحيح أكبر من صفر."
                    cat.isBlank() -> error = "اختار تصنيف أو اكتب تصنيف جديد."
                    else -> {
                        if (existing != null) vm.updateExpense(existing.copy(accountId = accountId, amount = a, direction = direction, category = cat, note = note.trim(), date = date.toString()), previousCategory = existing.category)
                        else vm.addExpense(Expense(accountId = accountId, amount = a, direction = direction, category = cat, note = note.trim(), date = date.toString()))
                        onClose()
                    }
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

// ---------- SMS import ----------
@Composable
fun SmsImportDialog(vm: ExpenseTrackerViewModel, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val results by vm.importResult.collectAsState()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("استيراد رسايل SMS") },
        text = {
            Column {
                Text("الصق رسايل البنك هنا — كل رسالة بتتوجه تلقائيًا لحسابها حسب رقم البطاقة (7900 للكريديت، 9014/5037 لحساب CIB، 0495 للبنك الأهلي)، والمكرر بيتخطى تلقائيًا. افصل بين الرسايل بسطر فاضي.")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text("رسايل SMS") },
                    placeholder = { Text("Your credit card ending with#7900 was charged for EGP 120.00 at PAYMOB-swvl on 19/11/26 at 08:24. Ref: 5cc4cc02", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                )
                results?.let { list ->
                    val added = list.count { it is SmsImportResult.Added }
                    val dups = list.count { it is SmsImportResult.Duplicate }
                    val bad = list.count { it is SmsImportResult.Unparsed || it is SmsImportResult.UnknownCard }
                    Spacer(Modifier.height(8.dp))
                    Text("اتضافت $added حركة جديدة · اتخطى $dups مكررة · $bad رسالة معرفناش نقراها", fontWeight = FontWeight.Bold)
                    list.filterIsInstance<SmsImportResult.Unparsed>().forEach { Text("؟ ${it.line}", color = Red, fontSize = 12.sp) }
                    list.filterIsInstance<SmsImportResult.UnknownCard>().forEach { Text("؟ بطاقة غير معروفة •••• ${it.last4}", color = Red, fontSize = 12.sp) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) vm.importSms(text) }) { Text("استيراد") } },
        dismissButton = { TextButton(onClick = onClose) { Text("إغلاق") } }
    )
}

// ---------- Opening balance ----------
@Composable
fun BalanceDialog(account: Account, vm: ExpenseTrackerViewModel, onClose: () -> Unit) {
    var balance by remember { mutableStateOf(piastersToInput(account.openingBalance)) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تعديل الرصيد") },
        text = {
            Column {
                Text("الباقي = رصيد الحساب + الوارد − المصروف")
                Text("${account.name} •••• ${account.last4}", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = balance, onValueChange = { balance = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("رصيد الحساب (ج.م)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                parseMoneyToPiasters(balance)?.let { vm.updateOpeningBalance(account, it) }
                onClose()
            }) { Text("احفظ الرصيد") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("تراجع") } }
    )
}

// ---------- JSON export / import ----------
@Composable
fun ExportImportDialog(vm: ExpenseTrackerViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val exportJson by vm.exportJson.collectAsState()
    var pendingExport by remember { mutableStateOf(false) }
    var pendingImportText by remember { mutableStateOf<String?>(null) }
    var importMsg by remember { mutableStateOf<String?>(null) }
    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null && exportJson != null) writeTextToUri(context, uri, exportJson!!)
        pendingExport = false; vm.clearExport()
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImportText = readTextFromUri(context, uri)
    }
    LaunchedEffect(exportJson) {
        if (pendingExport && exportJson != null) createLauncher.launch("expense-tracker-backup.json")
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تصدير / استيراد نسخة JSON") },
        text = {
            Column {
                Text("التصدير بيحفظ كل بياناتك (الحسابات بالأرصدة الافتتاحية، الحركات، الميزانيات، الاشتراكات، الأقساط) في ملف JSON تقدر تنقله لأي جهاز.")
                Spacer(Modifier.height(8.dp))
                Button(onClick = { pendingExport = true; vm.prepareExport() }, colors = ButtonDefaults.buttonColors(containerColor = Green), modifier = Modifier.fillMaxWidth()) {
                    Text("تصدير نسخة JSON")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { openLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.fillMaxWidth()) {
                    Text("استيراد نسخة JSON")
                }
                importMsg?.let { Text(it, fontWeight = FontWeight.Bold, color = if (it.startsWith("تم")) Green else Red) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("إغلاق") } },
        dismissButton = null
    )
    pendingImportText?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingImportText = null },
            title = { Text("استبدال البيانات؟") },
            text = { Text("الاستيراد هيمسح كل البيانات الحالية في التطبيق ويستبدلها بمحتوى ملف JSON. متأكد؟") },
            confirmButton = {
                TextButton(onClick = {
                    vm.importJsonText(json) { ok ->
                        importMsg = if (ok) "تم الاستيراد بنجاح." else "ملف غير صالح — متحفظش حاجة."
                    }
                    pendingImportText = null
                }) { Text("استبدال", color = Red) }
            },
            dismissButton = { TextButton(onClick = { pendingImportText = null }) { Text("تراجع") } }
        )
    }
}
