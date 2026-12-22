package com.ahmed.expensetracker.ui

import androidx.compose.ui.res.stringResource
import com.ahmed.expensetracker.data.accountCircleLabel
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.animation.animateColorAsState
import com.ahmed.expensetracker.AppLanguage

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material3.ModalDrawerSheet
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

/** لوحة ألوان الحسابات الجديدة — اللون بيتعيّن تلقائيًا حسب id الحساب. */
private val accountPalette = listOf(
    Color(0xFF34D399), Color(0xFFF472B6), Color(0xFF60A5FA), Color(0xFFF87171),
    Color(0xFF2DD4BF), Color(0xFFFACC15), Color(0xFFC084FC), Color(0xFFFB923C)
)

fun accountAccent(acc: Account): Color = when (acc.id) {
    SeedData.CIB_ACCOUNT_ID -> Color(0xFF38BDF8)
    SeedData.CREDIT_CARD_ID -> Color(0xFFA78BFA)
    SeedData.NBE_ACCOUNT_ID -> Color(0xFFFBBF24)
    else -> accountPalette[((acc.id % accountPalette.size) + accountPalette.size).toInt() % accountPalette.size]
}

/**
 * الاسم المعروض: أسماء الحسابات الجاهزة بتتترجم للعرض بس (المخزّن مبيتغيرش)،
 * وأي اسم عدّله المستخدم بيظهر زي ما هو في اللغتين.
 */
fun accountDisplayName(acc: Account): String = com.ahmed.expensetracker.displayAccountName(acc.name)

@Composable
private fun accountMark(acc: Account): String = when {
    acc.isCredit -> stringResource(R.string.credit_mark)
    acc.bank.isNotBlank() -> acc.bank.take(6)
    else -> accountDisplayName(acc).take(4)
}

/**
 * قائمة الحسابات الجانبية الخفيفة: دواير صغيرة رأسية في النص — اسم قصير بس
 * (CIB / Noon / NBE)، من غير كروت ولا أرقام ولا شرح، ودايرة إضافة حساب،
 * وتحت خالص زرار الإعدادات اللي بيفتح ورقة الإعدادات فوق الصفحة الحالية.
 * دوسة تختار الحساب وتقفل القائمة، وضغطة طويلة تفتح تعديل/حذف
 * من غير ما تغيّر الاختيار.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountDrawerContent(
    accounts: List<Account>,
    selectedId: Long,
    totals: Map<Long, AccountTotals>,
    onSelect: (Account) -> Unit,
    onAddAccount: () -> Unit = {},
    onEditAccount: (Account) -> Unit = {},
    onDeleteAccount: (Account) -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    ModalDrawerSheet(
        modifier = Modifier.width(300.dp),
        drawerContainerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Text(stringResource(R.string.accounts), fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Spacer(Modifier.height(20.dp))
            Column(
                Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                accounts.forEach { acc ->
                    AccountCircle(
                        account = acc,
                        selected = acc.id == selectedId,
                        onSelect = { onSelect(acc) },
                        onEdit = { onEditAccount(acc) },
                        onDelete = { onDeleteAccount(acc) }
                    )
                }
                // دايرة إضافة حساب
                val haptics = LocalHapticFeedback.current
                Box(
                    Modifier.size(56.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.5.dp, Color(0xFF16A34A), CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAddAccount()
                        }
                        .semantics { contentDescription = "add" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = stringResource(R.string.add_account),
                        tint = Color(0xFF14532D),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            // زرار الإعدادات تحت خالص — بيفتح الورقة فوق الصفحة الحالية
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().clickable { onOpenSettings() }
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(42.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text("⚙️", fontSize = 20.sp) }
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.settings), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

/** دايرة حساب واحدة: 56dp، المختارة أخضر غامق والأبيض عليها، والباقي أخضر فاتح هادي. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountCircle(
    account: Account,
    selected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (selected) Color(0xFF14532D) else Color(0xFFDCFCE7),
        animationSpec = tween(200), label = "circleBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else Color(0xFF14532D),
        animationSpec = tween(200), label = "circleFg"
    )
    val scale = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected) {
            scale.animateTo(1.08f, tween(100, easing = FastOutSlowInEasing))
            scale.animateTo(1f, tween(100, easing = FastOutSlowInEasing))
        }
    }
    val label = accountCircleLabel(account)
    val displayName = accountDisplayName(account)
    val selectedDesc = stringResource(R.string.selected_account)
    Box {
        Box(
            Modifier.size(56.dp)
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                .clip(CircleShape)
                .background(bg)
                .combinedClickable(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect()
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuOpen = true
                    }
                )
                .semantics {
                    contentDescription = if (selected) "$displayName — $selectedDesc" else displayName
                }
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                color = fg,
                fontWeight = FontWeight.Bold,
                fontSize = if (label.length <= 4) 12.sp else 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.edit)) },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { menuOpen = false; onEdit() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete), color = Red) },
                leadingIcon = {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = Red, modifier = Modifier.size(18.dp))
                },
                onClick = { menuOpen = false; onDelete() }
            )
        }
    }
}

@Composable
fun BalanceStrip(acc: Account, totals: AccountTotals, onEditBalance: () -> Unit) {
    AppCard {
        if (acc.isCredit) {
            Text(stringResource(R.string.credit_spent), fontWeight = FontWeight.Bold)
            AnimatedAmount(totals.out, 26.sp, color = Amber)
        } else {
            val remaining = totals.remaining(acc.openingBalance)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text(stringResource(R.string.account_balance), fontSize = 13.sp); Text(egp(acc.openingBalance), fontWeight = FontWeight.Bold) }
                Column { Text(stringResource(R.string.spent), fontSize = 13.sp); Text(egp(totals.out), fontWeight = FontWeight.Bold, color = Red) }
                Column { Text(stringResource(R.string.remaining), fontSize = 13.sp); AnimatedAmount(remaining, 16.sp, color = Green) }
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.balance_formula), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onEditBalance, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.edit_balance)) }
        }
    }
}

// ---------- Overview ----------

/** توقّع الأقساط على الرئيسية: ملتزم بيه الشهر الجاي والـ 3 شهور الجايين. */
@Composable
fun InstallmentForecastCard(forecast: InstallmentForecast) {
    AppCard {
        Text(stringResource(R.string.installment_forecast_title), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(stringResource(R.string.next_month), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                AnimatedAmount(forecast.nextMonthAmount, 20.sp, color = Amber)
            }
            Column {
                Text(stringResource(R.string.next_3_months), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                AnimatedAmount(forecast.next3MonthsAmount, 20.sp, color = Amber)
            }
            Column {
                Text(stringResource(R.string.active_installments), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                Text("${forecast.activeCount}", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }
        if (forecast.nextItemName != null && forecast.nextDueDate != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.next_installment_line, forecast.nextItemName, egp(forecast.nextAmount), localizedDate(forecast.nextDueDate)),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
        }
    }
}

/**
 * عدّادا دورة كشف الكريديت: الكشف الصادر المستحق (بزرار تأكيد الدفع)
 * والدورة الجديدة اللي بتتراكم من بعد يوم الإصدار، مع إعدادات الأيام.
 * الكريديت لسه "اتصرف بس" — مفيش رصيد ولا متبقي في أي حتة هنا.
 */
@Composable
fun CreditStatementCard(
    acc: Account,
    statement: CreditStatementUi,
    onMarkPaid: () -> Unit,
    onUndoPaid: () -> Unit
) {
    val context = LocalContext.current
    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
        if (granted) com.ahmed.expensetracker.work.StatementReminder.schedule(context)
    }
    AppCard {
        // الكشف الصادر المستحق
        Text(stringResource(R.string.statement_issued_title), fontWeight = FontWeight.Bold)
        Text(
            stringResource(
                R.string.statement_period,
                statement.issued.start.dayOfMonth, monthName(statement.issued.start.monthValue),
                statement.issued.end.dayOfMonth, monthName(statement.issued.end.monthValue)
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 13.sp
        )
        if (statement.issuedPaid) {
            Text(
                stringResource(R.string.statement_paid_done),
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 18.sp
            )
            TextButton(onClick = onUndoPaid) {
                Text(stringResource(R.string.statement_undo_paid))
            }
        } else {
            AnimatedAmount(statement.issuedAmount, 26.sp, color = Amber)
            Text(
                stringResource(
                    R.string.statement_due_date,
                    statement.issued.dueDate.dayOfMonth,
                    monthName(statement.issued.dueDate.monthValue)
                ),
                color = Amber, fontWeight = FontWeight.Bold, fontSize = 13.sp
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onMarkPaid,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.statement_paid_button)) }
        }
        Spacer(Modifier.height(12.dp))
        // الدورة الجديدة المتراكمة
        Text(stringResource(R.string.statement_accumulating_title), fontWeight = FontWeight.Bold)
        AnimatedAmount(statement.accumulatingAmount, 22.sp, color = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(
                R.string.statement_accumulating_note,
                statement.accumulating.start.dayOfMonth,
                monthName(statement.accumulating.start.monthValue),
                monthName(statement.accumulating.statementMonth.monthValue)
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 13.sp
        )
        if (!notifGranted) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.statement_enable_notifications)) }
        }
    }
}
