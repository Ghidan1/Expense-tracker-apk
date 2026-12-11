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
fun OverviewSection(data: OverviewData?) {
    val today = LocalDate.now()
    SectionTitle("نظرة عامة")
    if (data == null) {
        AppCard { Text("جارٍ حساب النظرة العامة…", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
        return
    }
    AppCard {
        Text("إجمالي مصروف ${arabicMonthName(YearMonth.now())}", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        AnimatedAmount(data.monthOut, 30.sp, color = Green)
        Text("${data.count} حركة الشهر ده · متوسط يومي ${egp(data.avg)}")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatMini("دخل الشهر ده", egp(data.monthIn), Modifier.weight(1f))
        StatMini("الصافي", egp(data.monthIn - data.monthOut), Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatMini("النهارده", egp(data.todayOut), Modifier.weight(1f))
        StatMini("الأسبوع ده", "صرف ${egp(data.weekOut)}\nدخل ${egp(data.weekIn)}", Modifier.weight(1f))
    }
    Text("من السبت ${data.weekStart.dayOfMonth} ${arabicMonths[data.weekStart.monthValue - 1]} للجمعة ${data.weekEnd.dayOfMonth} ${arabicMonths[data.weekEnd.monthValue - 1]}",
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), fontSize = 12.sp)
    // رسم بياني 7 أيام — أعمدة بتكبر بأنيميشن
    AppCard {
        Text("آخر 7 أيام", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            data.weekBars.forEach { bar ->
                ChartBar(bar, bar.date == today)
            }
        }
    }
    // أكتر حاجة بتصرف عليها
    AppCard {
        Text("أكتر حاجة بتصرف عليها الشهر ده", fontWeight = FontWeight.Bold)
        if (data.ranked.isEmpty()) {
            Text("لسه مفيش مصاريف الشهر ده.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        } else {
            data.ranked.forEach { (cat, amt, pct) ->
                Column(Modifier.padding(vertical = 4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cat); Text("${egp(amt)} · $pct%")
                    }
                    AnimatedProgress(
                        target = if (data.monthOut > 0) amt.toFloat() / data.monthOut.toFloat() else 0f,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun ChartBar(bar: DayBar, isToday: Boolean) {
    val heightFrac by animateFloatAsState(
        targetValue = bar.frac,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "bar"
    )
    val h = (heightFrac * 70).coerceAtLeast(if (bar.out > 0) 8f else 2f)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        Box(
            Modifier.size(22.dp, h.dp).clip(RoundedCornerShape(6.dp))
                .background(if (isToday) Amber else Green)
        )
        Text(arabicWeekdays[bar.date.dayOfWeek.value % 7].take(3), fontSize = 10.sp)
        Text("${bar.date.dayOfMonth}", fontSize = 10.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun StatMini(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.padding(vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) { Column(Modifier.padding(14.dp)) { Text(label, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 13.sp); Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp) } }
}

// ---------- Budgets ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetsSection(
    vm: ExpenseTrackerViewModel,
    budgets: List<Budget>,
    spentByCat: Map<String, Long>,
    usedCats: List<String>
) {
    var expanded by remember { mutableStateOf(true) }
    var category by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }
    val suggestions = remember(usedCats) { (expenseCategories + usedCats).distinct() }

    CollapsibleSection("ميزانيات الشهر", expanded, { expanded = !expanded }) {
        AppCard {
            Text("تصنيف جديد أو اختر من الاقتراحات:", fontSize = 13.sp)
            FlowRow { suggestions.forEach { Chip(it, category == it) { category = it } } }
            OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("التصنيف") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = limit, onValueChange = { limit = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("الحد الشهري (ج.م)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val l = parseMoneyToPiasters(limit)
                    if (category.isNotBlank() && l != null && l > 0) { vm.saveBudget(category.trim(), l); category = ""; limit = "" }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Green), modifier = Modifier.fillMaxWidth()
            ) { Text("حفظ الميزانية") }
        }
        if (budgets.isEmpty()) {
            AppCard { Text("لسه محددتش أي ميزانية للشهر ده — ضيف أول ميزانية من فوق.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
        } else {
            budgets.forEach { b ->
                val spent = spentByCat[b.category] ?: 0L
                val pct = if (b.monthlyLimit > 0) spent.toDouble() / b.monthlyLimit.toDouble() else 0.0
                val remaining = b.monthlyLimit - spent
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(b.category, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { vm.deleteBudget(b) }) { Icon(Icons.Default.Delete, contentDescription = "حذف") }
                    }
                    Text("${egp(spent)} / ${egp(b.monthlyLimit)}")
                    AnimatedProgress(
                        target = pct.toFloat(),
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (pct >= 1) Red else if (pct >= 0.8) Amber else Green
                    )
                    when {
                        pct >= 1 -> Text("عدّيت الميزانية بـ ${egp(-remaining)}", color = Red, fontWeight = FontWeight.Bold)
                        pct >= 0.8 -> Text("قربت تخلّصها — فاضل ${egp(remaining)}", color = Amber, fontWeight = FontWeight.Bold)
                        else -> Text("فاضل ${egp(remaining)}", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
}

// ---------- Subscriptions ----------
@Composable
fun SubscriptionsSection(vm: ExpenseTrackerViewModel, subs: List<Subscription>, suggestions: List<SubscriptionSuggestion>) {
    var expanded by remember { mutableStateOf(true) }
    var editing by remember { mutableStateOf<Subscription?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var prefill by remember { mutableStateOf<SubscriptionSuggestion?>(null) }
    val today = LocalDate.now()

    CollapsibleSection("الاشتراكات المتكررة", expanded, { expanded = !expanded }) {
        Button(onClick = { prefill = null; editing = null; showForm = true }, colors = ButtonDefaults.buttonColors(containerColor = Green)) {
            Text("+ اشتراك")
        }
        if (subs.isEmpty()) {
            AppCard { Text("لسه مفيش اشتراكات متتبَّعة — ضيف أول اشتراك من زر +.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
        } else {
            subs.forEach { s ->
                val next = parseDate(s.nextRenewalDate)
                val days = ChronoUnit.DAYS.between(today, next)
                val badge = when {
                    days < 0 -> "عدّى ميعاد التجديد"
                    days == 0L -> "بيجدد النهاردة"
                    days == 1L -> "بيجدد بكره"
                    else -> "فاضل $days يوم"
                }
                val badgeColor = if (days <= 7) Amber else Green
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(s.name, fontWeight = FontWeight.Bold)
                            Text("${egp(s.amount)} · ${if (s.cycle == "monthly") "شهري" else "سنوي"}")
                            Text("التجديد الجاي: ${arabicDate(next)}")
                            Text(badge, color = badgeColor, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            IconButton(onClick = { editing = s; showForm = true }) { Icon(Icons.Default.Edit, contentDescription = "تعديل") }
                            IconButton(onClick = { vm.deleteSubscription(s) }) { Icon(Icons.Default.Delete, contentDescription = "حذف") }
                        }
                    }
                }
            }
        }
        if (suggestions.isNotEmpty()) {
            AppCard {
                Text("لقينا خصومات متكررة شبه اشتراكات", fontWeight = FontWeight.Bold)
                Text("نفس التاجر ونفس المبلغ اتكرروا في شهرين مختلفين أو أكتر:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                suggestions.forEach { sug ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${sug.name} — ${egp(sug.amount)}\n${sug.months.size} شهور: ${sug.months.joinToString("، ")}", modifier = Modifier.weight(1f))
                        Button(onClick = { prefill = sug; editing = null; showForm = true }, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text("تتبّع") }
                    }
                }
            }
        }
    }
    if (showForm) {
        SubscriptionDialog(vm = vm, existing = editing, prefill = prefill) { showForm = false; editing = null; prefill = null }
    }
}

@Composable
fun SubscriptionDialog(vm: ExpenseTrackerViewModel, existing: Subscription?, prefill: SubscriptionSuggestion?, onClose: () -> Unit) {
    var name by remember { mutableStateOf(existing?.name ?: prefill?.name ?: "") }
    var amount by remember { mutableStateOf(existing?.amount?.let { piastersToInput(it) } ?: prefill?.amount?.let { piastersToInput(it) } ?: "") }
    var cycle by remember { mutableStateOf(existing?.cycle ?: "monthly") }
    var next by remember { mutableStateOf(parseDate(existing?.nextRenewalDate ?: LocalDate.now().plusMonths(1).toString())) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (existing != null) "تعديل الاشتراك" else "اشتراك جديد") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("اسم الاشتراك") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    amount, { amount = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("المبلغ (ج.م)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row { Chip("شهري", cycle == "monthly") { cycle = "monthly" }; Chip("سنوي", cycle == "yearly") { cycle = "yearly" } }
                DateField("التجديد الجاي", next) { next = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = parseMoneyToPiasters(amount)
                if (name.isNotBlank() && a != null && a > 0) {
                    if (existing != null) vm.updateSubscription(existing.copy(name = name.trim(), amount = a, cycle = cycle, nextRenewalDate = next.toString()))
                    else vm.addSubscription(Subscription(accountId = vm.selectedAccountId.value, name = name.trim(), amount = a, cycle = cycle, nextRenewalDate = next.toString()))
                    onClose()
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

// ---------- Compare ----------
@Composable
fun CompareSection(vm: ExpenseTrackerViewModel) {
    var expanded by remember { mutableStateOf(true) }
    var monthA by remember { mutableStateOf(YearMonth.now().minusMonths(1)) }
    var monthB by remember { mutableStateOf(YearMonth.now()) }
    var result by remember { mutableStateOf<Triple<MonthSummary, MonthSummary, Map<String, Pair<Long, Long>>>?>(null) }
    val scope = rememberCoroutineScope()

    CollapsibleSection("مقارنة شهر بشهر", expanded, { expanded = !expanded }) {
        AppCard {
            MonthStepper("الشهر الأول", monthA) { monthA = it }
            MonthStepper("الشهر التاني", monthB) { monthB = it }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    // المقارنة من استعلامات SQL في الخلفية — مش مسح للحركات في الواجهة.
                    scope.launch { result = vm.compareMonths(monthA, monthB) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Green), modifier = Modifier.fillMaxWidth()
            ) { Text("قارن") }
            result?.let { (a, b, table) ->
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(arabicMonthName(monthA), fontWeight = FontWeight.Bold)
                        Text("صرف: ${egp(a.totalOut)}"); Text("دخل: ${egp(a.totalIn)}"); Text("حركات: ${a.count}")
                    }
                    Column(Modifier.weight(1f)) {
                        Text(arabicMonthName(monthB), fontWeight = FontWeight.Bold)
                        Text("صرف: ${egp(b.totalOut)}"); Text("دخل: ${egp(b.totalIn)}"); Text("حركات: ${b.count}")
                    }
                }
                val diff = b.totalOut - a.totalOut
                Spacer(Modifier.height(8.dp))
                val verdictBg = if (diff <= 0) Green else Red
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(verdictBg.copy(alpha = 0.15f)).padding(12.dp)) {
                    Text(
                        if (diff <= 0) "صرفت أقل بـ ${egp(-diff)} في ${arabicMonthName(monthB)} عن ${arabicMonthName(monthA)} ✓"
                        else "صرفت أكتر بـ ${egp(diff)} في ${arabicMonthName(monthB)} عن ${arabicMonthName(monthA)}",
                        color = verdictBg, fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("التصنيف | ${arabicMonthName(monthA)} | ${arabicMonthName(monthB)} | الفرق", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                table.entries.sortedByDescending { it.value.second + it.value.first }.forEach { (cat, ab) ->
                    val d = ab.second - ab.first
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cat, modifier = Modifier.weight(1f))
                        Text(egp(ab.first), modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text(egp(ab.second), modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text(
                            (if (d > 0) "+" else "") + egp(d),
                            color = if (d > 0) Red else if (d < 0) Green else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            modifier = Modifier.weight(1f), textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonthStepper(label: String, value: YearMonth, onChange: (YearMonth) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { onChange(value.minusMonths(1)) }) { Text("‹") }
            Text(arabicMonthName(value), modifier = Modifier.padding(horizontal = 8.dp))
            OutlinedButton(onClick = { onChange(value.plusMonths(1)) }) { Text("›") }
        }
    }
}

// ---------- Movements ----------
@OptIn(ExperimentalLayoutApi::class)
