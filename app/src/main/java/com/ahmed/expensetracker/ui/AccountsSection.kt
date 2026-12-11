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

@Composable
fun AccountsGrid(
    accounts: List<Account>,
    selectedId: Long,
    totals: Map<Long, AccountTotals>,
    vm: ExpenseTrackerViewModel,
    seenKeys: MutableSet<Any>,
    onEditBalance: () -> Unit
) {
    accounts.chunked(2).forEach { row ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            row.forEach { acc ->
                CompactAccountCard(
                    acc = acc,
                    selected = acc.id == selectedId,
                    totals = totals[acc.id] ?: AccountTotals(0L, 0L),
                    seenKeys = seenKeys,
                    onSelect = { vm.selectAccount(acc.id) },
                    onEditBalance = onEditBalance,
                    modifier = Modifier.weight(1f)
                )
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
fun CompactAccountCard(
    acc: Account,
    selected: Boolean,
    totals: AccountTotals,
    seenKeys: MutableSet<Any>,
    onSelect: () -> Unit,
    onEditBalance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (pressMod, pressSource) = rememberPressScale()
    val bg = if (selected) Green else MaterialTheme.colorScheme.surface
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    val sub = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
    Card(
        modifier = modifier
            .enterOnce(seenKeys, "acc:${acc.id}")
            .then(pressMod)
            .clickable(interactionSource = pressSource, indication = null) { onSelect() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 2.dp else 0.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (acc.id) {
                        SeedData.CIB_ACCOUNT_ID -> "حساب CIB"
                        SeedData.CREDIT_CARD_ID -> "كريديت CIB"
                        else -> "البنك الأهلي"
                    }, color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1
                )
                if (acc.isCredit) Text("كريديت", color = AmberDark, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            Text("•••• ${acc.last4}", color = sub, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            if (acc.isCredit) {
                Text("اتصرف", color = sub, fontSize = 11.sp)
                Text(egp(totals.out), color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
            } else {
                val remaining = totals.remaining(acc.openingBalance)
                Text("الباقي", color = sub, fontSize = 11.sp)
                Text(egp(remaining), color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                Text("اتصرف ${egp(totals.out)}", color = sub, fontSize = 11.sp, maxLines = 1)
                if (selected) {
                    TextButton(onClick = onEditBalance, modifier = Modifier.height(28.dp)) {
                        Text("تعديل", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun BalanceStrip(acc: Account, totals: AccountTotals, onEditBalance: () -> Unit) {
    AppCard {
        if (acc.isCredit) {
            Text("اتصرف من الكريديت", fontWeight = FontWeight.Bold)
            AnimatedAmount(totals.out, 26.sp, color = Amber)
        } else {
            val remaining = totals.remaining(acc.openingBalance)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("رصيد الحساب", fontSize = 13.sp); Text(egp(acc.openingBalance), fontWeight = FontWeight.Bold) }
                Column { Text("اتصرف", fontSize = 13.sp); Text(egp(totals.out), fontWeight = FontWeight.Bold, color = Red) }
                Column { Text("الباقي", fontSize = 13.sp); AnimatedAmount(remaining, 16.sp, color = Green) }
            }
            Spacer(Modifier.height(8.dp))
            Text("الباقي = رصيد الحساب + الوارد − المصروف", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onEditBalance, modifier = Modifier.fillMaxWidth()) { Text("تعديل الرصيد") }
        }
    }
}

// ---------- Overview ----------

/** توقّع الأقساط على الرئيسية: ملتزم بيه الشهر الجاي والـ 3 شهور الجايين. */
@Composable
fun InstallmentForecastCard(forecast: InstallmentForecast) {
    AppCard {
        Text("التزامات الأقساط الجاية", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("الشهر الجاي", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                AnimatedAmount(forecast.nextMonthAmount, 20.sp, color = Amber)
            }
            Column {
                Text("الـ 3 شهور الجايين", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                AnimatedAmount(forecast.next3MonthsAmount, 20.sp, color = Amber)
            }
            Column {
                Text("أقساط شغالة", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                Text("${forecast.activeCount}", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }
        if (forecast.nextItemName != null && forecast.nextDueDate != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                "أقرب قسط: ${forecast.nextItemName} — ${egp(forecast.nextAmount)} يوم ${arabicDate(forecast.nextDueDate)}",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
        }
    }
}
