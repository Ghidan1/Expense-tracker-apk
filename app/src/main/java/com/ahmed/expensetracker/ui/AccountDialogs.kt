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
import androidx.compose.foundation.verticalScroll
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

/**
 * إضافة/تعديل حساب: الاسم، البنك، النوع (خصم مباشر/كريديت)، آخر 4 أرقام،
 * بطاقة مرتبطة اختيارية، ورصيد افتتاحي لحسابات الخصم بس
 * (الكريديت مصروف فقط — من غير أي رصيد).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountFormDialog(
    vm: ExpenseTrackerViewModel,
    existing: Account?,
    onClose: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var bank by remember { mutableStateOf(existing?.bank ?: "") }
    var kind by remember { mutableStateOf(existing?.kind ?: "debit") }
    var last4 by remember { mutableStateOf(existing?.last4 ?: "") }
    var linked by remember { mutableStateOf(existing?.linkedCardLast4 ?: "") }
    var opening by remember {
        mutableStateOf(existing?.openingBalance?.let { piastersToInput(it) } ?: "")
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (existing != null) "تعديل الحساب" else "إضافة حساب") },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                OutlinedTextField(
                    name, { name = it }, label = { Text("اسم الحساب") },
                    placeholder = { Text("مثال: حساب البنك الأهلي") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    bank, { bank = it }, label = { Text("البنك (اختياري)") },
                    placeholder = { Text("مثال: CIB أو NBE أو QNB") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("نوع الحساب:", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                FlowRow {
                    Chip("حساب خصم مباشر", kind == "debit") { kind = "debit" }
                    Chip("كريديت كارد", kind == "credit") { kind = "credit" }
                }
                if (kind == "credit") {
                    Text(
                        "الكريديت بيظهر اللي اتصرف بس — من غير رصيد — وتبويب الأقساط بيظهر معاه.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                OutlinedTextField(
                    last4, { last4 = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("آخر 4 أرقام من الحساب/البطاقة") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    linked, { linked = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("آخر 4 أرقام من بطاقة مرتبطة (اختياري)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "الأرقام دي هي اللي رسايل البنك بتتوجه بيها للحساب تلقائيًا في \"إضافة من رسالة\".",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                if (kind == "debit") {
                    OutlinedTextField(
                        opening, { opening = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("الرصيد الافتتاحي (ج.م)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                error?.let { Text(it, color = Red, fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val openingPiasters = if (opening.isBlank()) 0L else parseMoneyToPiasters(opening)
                when {
                    name.isBlank() -> error = "اكتب اسم للحساب."
                    last4.length != 4 -> error = "آخر 4 أرقام لازم تكون 4 أرقام بالضبط."
                    linked.isNotBlank() && linked.length != 4 ->
                        error = "أرقام البطاقة المرتبطة لازم تكون 4 أرقام أو سيبها فاضية."
                    kind == "debit" && openingPiasters == null ->
                        error = "الرصيد الافتتاحي مش رقم صحيح."
                    else -> {
                        val linkedValue = linked.takeIf { it.isNotBlank() }
                        if (existing != null) {
                            vm.editAccount(
                                existing.copy(
                                    name = name.trim(), bank = bank.trim(), kind = kind,
                                    last4 = last4, linkedCardLast4 = linkedValue,
                                    openingBalance = if (kind == "credit") 0L else (openingPiasters ?: 0L)
                                )
                            ) { onClose() }
                        } else {
                            vm.addAccount(
                                name = name.trim(), bank = bank.trim(), kind = kind,
                                last4 = last4, linkedCardLast4 = linkedValue,
                                openingBalance = if (kind == "credit") 0L else (openingPiasters ?: 0L)
                            ) { onClose() }
                        }
                    }
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

/**
 * حذف حساب: تحذير صريح إن كل حركاته وأقساطه وميزانياته واشتراكاته هتتحذف معاه.
 * آخر حساب فاضل مينفعش يتحذف — بنشرح بدل ما نعرض زر حذف مش هيشتغل.
 */
@Composable
fun DeleteAccountDialog(
    vm: ExpenseTrackerViewModel,
    account: Account,
    accountCount: Int,
    onClose: () -> Unit
) {
    if (accountCount <= 1) {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text("مينفعش تحذف الحساب ده") },
            text = {
                Text(
                    "ده الحساب الوحيد اللي في التطبيق، ولازم يفضل حساب واحد على الأقل. " +
                        "ضيف حساب تاني الأول لو عايز تحذف \"${account.name}\"."
                )
            },
            confirmButton = { TextButton(onClick = onClose) { Text("تمام") } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("حذف حساب \"${account.name}\"؟") },
        text = {
            Text(
                "هيتحذف الحساب (•••• ${account.last4}) وكل اللي يخصه نهائيًا: " +
                    "الحركات، والأقساط، والميزانيات، والاشتراكات بتاعته. " +
                    "العملية دي مش هتقدر ترجّع فيها."
            )
        },
        confirmButton = {
            TextButton(onClick = { vm.deleteAccount(account) { onClose() } }) {
                Text("حذف نهائي", color = Red, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("تراجع") } }
    )
}
