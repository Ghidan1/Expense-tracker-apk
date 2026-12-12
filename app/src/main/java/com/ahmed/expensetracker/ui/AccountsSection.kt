package com.ahmed.expensetracker.ui

import androidx.compose.ui.res.stringResource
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
 * قائمة الحسابات الجانبية: بتظهر من اليمين (بداية RTL) من زرار فوق،
 * واختيار حساب بيقفلها ويرجع المحتوى بعرض الشاشة كله.
 * الكريديت بيظهر اللي اتصرف بس — من غير أي رصيد.
 */
@Composable
fun AccountDrawerContent(
    accounts: List<Account>,
    selectedId: Long,
    totals: Map<Long, AccountTotals>,
    onSelect: (Account) -> Unit,
    onAddAccount: () -> Unit = {},
    onEditAccount: (Account) -> Unit = {},
    onDeleteAccount: (Account) -> Unit = {},
    language: String = AppLanguage.ARABIC,
    onLanguageChange: (String) -> Unit = {},
    dark: Boolean = false,
    onToggleDark: () -> Unit = {}
) {
    ModalDrawerSheet(
        modifier = Modifier.width(300.dp),
        drawerContainerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
        ) {
            Text(stringResource(R.string.accounts), fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text(
                stringResource(R.string.drawer_hint),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )
            accounts.forEach { acc ->
                val selected = acc.id == selectedId
                val accent = accountAccent(acc)
                val accTotals = totals[acc.id] ?: AccountTotals(0L, 0L)
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                        .clickable { onSelect(acc) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) accent.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        if (selected) 2.dp else 1.dp,
                        if (selected) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 2.dp else 0.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .background(if (selected) accent else accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                accountMark(acc),
                                color = if (selected) Color(0xFF0F172A) else accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(accountDisplayName(acc), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            val linked = acc.linkedCardLast4
                            Text(
                                "•••• ${acc.last4}" +
                                    if (!linked.isNullOrBlank() && linked != acc.last4)
                                        stringResource(R.string.linked_card, linked) else "",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (acc.isCredit) stringResource(R.string.spent) else stringResource(R.string.remaining),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                fontSize = 11.sp
                            )
                            AnimatedAmount(
                                value = if (acc.isCredit) accTotals.out
                                else accTotals.remaining(acc.openingBalance),
                                fontSize = 17.sp,
                                color = accent
                            )
                        }
                        if (selected) {
                            Box(
                                Modifier.size(28.dp).clip(CircleShape).background(accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = stringResource(R.string.selected_account),
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { onEditAccount(acc) }) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.edit), fontSize = 13.sp)
                        }
                        TextButton(onClick = { onDeleteAccount(acc) }) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = Red)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.delete), fontSize = 13.sp, color = Red)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onAddAccount,
                colors = ButtonDefaults.buttonColors(containerColor = Green),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.add_account), fontWeight = FontWeight.Bold)
            }
            Text(
                stringResource(R.string.add_account_hint),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
            // ---------- الإعدادات: اللغة + المظهر ----------
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.settings), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                stringResource(R.string.language),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
            )
            Row {
                Chip(stringResource(R.string.language_arabic), language == AppLanguage.ARABIC) {
                    onLanguageChange(AppLanguage.ARABIC)
                }
                Chip(stringResource(R.string.language_english), language == AppLanguage.ENGLISH) {
                    onLanguageChange(AppLanguage.ENGLISH)
                }
            }
            Text(
                stringResource(R.string.appearance),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
            )
            OutlinedButton(onClick = onToggleDark) {
                Text(stringResource(if (dark) R.string.theme_light else R.string.theme_dark))
            }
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
