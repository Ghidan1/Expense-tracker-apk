package com.ahmed.expensetracker.ui

import androidx.compose.ui.res.stringResource
import com.ahmed.expensetracker.canonicalCategory
import com.ahmed.expensetracker.displayCategory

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
    val errorAmount = stringResource(R.string.error_amount)
    val errorCategory = stringResource(R.string.error_category)
    val presets = if (direction == "out") expenseCategories else incomeCategories
    val chips = remember(direction, usedCats) { (presets + usedCats).distinct() }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(if (existing != null) R.string.edit_movement else R.string.new_movement)) },
        text = {
            Column {
                Text(stringResource(R.string.account_label), fontWeight = FontWeight.Bold)
                FlowRow {
                    accounts.forEach { acc ->
                        Chip("${accountDisplayName(acc)} •••• ${acc.last4}", accountId == acc.id) { accountId = acc.id }
                    }
                }
                Row(Modifier.padding(vertical = 4.dp)) {
                    Chip(stringResource(R.string.expense), direction == "out") { direction = "out"; category = "" }
                    Chip(stringResource(R.string.income), direction == "in") { direction = "in"; category = "" }
                }
                OutlinedTextField(
                    value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.amount_egp)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.category_label), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                FlowRow {
                    chips.forEach { Chip(displayCategory(it), category == it) { category = it; showCustomCat = false } }
                    Chip(stringResource(R.string.new_category), showCustomCat) { showCustomCat = true; category = "" }
                }
                if (showCustomCat) {
                    OutlinedTextField(customCat, { customCat = it }, label = { Text(stringResource(R.string.new_category_name)) }, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.description_merchant)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                DateField(stringResource(R.string.date), date, maxToday = true) { date = it }
                error?.let { Text(it, color = Red, fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = parseMoneyToPiasters(amount)
                val cat = canonicalCategory(if (showCustomCat) customCat else category)
                when {
                    a == null || a <= 0 -> error = errorAmount
                    cat.isBlank() -> error = errorCategory
                    else -> {
                        if (existing != null) vm.updateExpense(existing.copy(accountId = accountId, amount = a, direction = direction, category = cat, note = note.trim(), date = date.toString()), previousCategory = existing.category)
                        else vm.addExpense(Expense(accountId = accountId, amount = a, direction = direction, category = cat, note = note.trim(), date = date.toString()))
                        onClose()
                    }
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } }
    )
}

// ---------- Opening balance ----------
@Composable
fun BalanceDialog(account: Account, vm: ExpenseTrackerViewModel, onClose: () -> Unit) {
    var balance by remember { mutableStateOf(piastersToInput(account.openingBalance)) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.edit_balance)) },
        text = {
            Column {
                Text(stringResource(R.string.balance_formula))
                Text("${accountDisplayName(account)} •••• ${account.last4}", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = balance, onValueChange = { balance = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.account_balance_egp)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                parseMoneyToPiasters(balance)?.let { vm.updateOpeningBalance(account, it) }
                onClose()
            }) { Text(stringResource(R.string.save_balance)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.back)) } }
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
    var importOk by remember { mutableStateOf(false) }
    val importSuccess = stringResource(R.string.import_success)
    val importFailed = stringResource(R.string.import_failed)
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
        title = { Text(stringResource(R.string.export_import_title)) },
        text = {
            Column {
                Text(stringResource(R.string.export_import_desc))
                Spacer(Modifier.height(8.dp))
                Button(onClick = { pendingExport = true; vm.prepareExport() }, colors = ButtonDefaults.buttonColors(containerColor = Green), modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.export_json))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { openLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.import_json))
                }
                importMsg?.let { Text(it, fontWeight = FontWeight.Bold, color = if (importOk) Green else Red) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
        dismissButton = null
    )
    pendingImportText?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingImportText = null },
            title = { Text(stringResource(R.string.replace_data_title)) },
            text = { Text(stringResource(R.string.replace_data_body)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.importJsonText(json) { ok ->
                        importOk = ok
                        importMsg = if (ok) importSuccess else importFailed
                    }
                    pendingImportText = null
                }) { Text(stringResource(R.string.replace), color = Red) }
            },
            dismissButton = { TextButton(onClick = { pendingImportText = null }) { Text(stringResource(R.string.back)) } }
        )
    }
}
