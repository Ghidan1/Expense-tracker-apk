package com.ahmed.expensetracker.ui

import androidx.compose.ui.res.stringResource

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

@Composable
fun InstallmentsSection(list: List<Installment>, vm: ExpenseTrackerViewModel, seenKeys: MutableSet<Any>, account: Account) {
    // القائمة جاية من حساب الكريديت المختار أصلًا — أي حساب كريديت، مش واحد بعينه
    val creditList = list.filter { it.accountId == account.id }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Installment?>(null) }
    var deleting by remember { mutableStateOf<Installment?>(null) }

    val totalMonthly = remember(creditList) { creditList.filter { !it.isDone }.sumOf { it.monthlyAmount } }
    val totalRemaining = remember(creditList) { creditList.sumOf { it.remainingAmount } }
    val totalPaid = remember(creditList) { creditList.sumOf { it.paidAmount } }
    val totalAll = remember(creditList) { creditList.sumOf { it.totalAmount } }
    val active = remember(creditList) { creditList.count { !it.isDone } }
    val done = remember(creditList) { creditList.count { it.isDone } }
    val pct = if (totalAll > 0) totalPaid.toDouble() / totalAll.toDouble() else 0.0

    SectionTitle(stringResource(R.string.installments_title, accountDisplayName(account), account.last4))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatMini(stringResource(R.string.total_monthly_installment), egp(totalMonthly), Modifier.weight(1f))
        StatMini(stringResource(R.string.total_remaining), egp(totalRemaining), Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatMini(stringResource(R.string.paid_so_far), stringResource(R.string.paid_of_total, egp(totalPaid), egp(totalAll)), Modifier.weight(1f))
        StatMini(stringResource(R.string.overall_repayment), "${(pct * 100).toInt()}%", Modifier.weight(1f))
    }
    AnimatedProgress(
        target = pct.toFloat(),
        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
    )
    Text(stringResource(R.string.installments_active_done, active, done), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
    Spacer(Modifier.height(8.dp))
    Button(onClick = { editing = null; showForm = true }, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text(stringResource(R.string.new_installment)) }
    if (creditList.isEmpty()) {
        AppCard { Text(stringResource(R.string.no_installments), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
    }
    creditList.forEach { inst ->
        key(inst.id) {
        val (pressMod, pressSource) = rememberPressScale()
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .enterOnce(seenKeys, "inst:${inst.id}")
                .then(pressMod)
                .clickable(interactionSource = pressSource, indication = null) { editing = inst; showForm = true },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(inst.itemName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(stringResource(if (inst.isDone) R.string.done else R.string.active), color = if (inst.isDone) Green else Amber, fontWeight = FontWeight.Bold)
                }
                if (inst.note.isNotBlank()) Text(inst.note, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                Text(stringResource(R.string.installment_amounts, egp(inst.monthlyAmount), egp(inst.totalAmount)))
                Text(stringResource(R.string.first_installment, localizedDate(parseDate(inst.firstInstallmentDate))))
                Text(stringResource(R.string.installment_progress, inst.monthsPaid, inst.totalMonths, egp(inst.paidAmount), inst.remainingMonths, egp(inst.remainingAmount)))
                Text(stringResource(R.string.next_installment, localizedDate(parseDate(vm.nextInstallmentDate(inst)))))
                AnimatedProgress(
                    target = inst.progress,
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = if (inst.isDone) Green else Amber
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!inst.isDone) {
                        Button(onClick = { vm.markInstallmentPaid(inst) }, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text(stringResource(R.string.mark_paid)) }
                    }
                    OutlinedButton(onClick = { editing = inst; showForm = true }) { Text(stringResource(R.string.edit)) }
                    TextButton(onClick = { deleting = inst }) { Text(stringResource(R.string.delete), color = Red) }
                }
            }
        }
        }
    }
    if (showForm) InstallmentDialog(vm = vm, existing = editing, accountId = account.id) { showForm = false; editing = null }
    deleting?.let { inst ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_installment_title)) },
            text = { Text(stringResource(R.string.delete_installment_body, inst.itemName)) },
            confirmButton = { TextButton(onClick = { vm.deleteInstallment(inst); deleting = null }) { Text(stringResource(R.string.delete), color = Red) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.back)) } }
        )
    }
}

@Composable
fun InstallmentDialog(vm: ExpenseTrackerViewModel, existing: Installment?, accountId: Long, onClose: () -> Unit) {
    var name by remember { mutableStateOf(existing?.itemName ?: "") }
    var monthly by remember { mutableStateOf(existing?.monthlyAmount?.let { piastersToInput(it) } ?: "") }
    var months by remember { mutableStateOf(existing?.totalMonths?.toString() ?: "") }
    var paid by remember { mutableStateOf(existing?.monthsPaid?.toString() ?: "0") }
    var first by remember { mutableStateOf(parseDate(existing?.firstInstallmentDate ?: LocalDate.now().toString())) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    val total = (parseMoneyToPiasters(monthly) ?: 0L) * (months.toIntOrNull() ?: 0)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(if (existing != null) R.string.edit_installment else R.string.new_installment_title)) },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.item_name)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(monthly, { monthly = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.monthly_installment_egp)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(months, { months = it.filter { c -> c.isDigit() } }, label = { Text(stringResource(R.string.total_months)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(paid, { paid = it.filter { c -> c.isDigit() } }, label = { Text(stringResource(R.string.months_paid_question)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                DateField(stringResource(R.string.first_installment_date), first) { first = it }
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.note_optional)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.installment_total_price, egp(total)), fontWeight = FontWeight.Bold, color = Amber)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val m = parseMoneyToPiasters(monthly); val n = months.toIntOrNull()
                if (name.isNotBlank() && m != null && m > 0 && n != null && n > 0) {
                    val p = (paid.toIntOrNull() ?: 0).coerceIn(0, n)
                    if (existing != null) vm.updateInstallment(existing.copy(itemName = name.trim(), monthlyAmount = m, totalMonths = n, monthsPaid = p, firstInstallmentDate = first.toString(), note = note.trim()))
                    else vm.addInstallment(Installment(accountId = accountId, itemName = name.trim(), monthlyAmount = m, totalMonths = n, monthsPaid = p, firstInstallmentDate = first.toString(), note = note.trim()))
                    onClose()
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } }
    )
}

