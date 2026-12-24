package com.ahmed.expensetracker.ui

import androidx.compose.ui.res.pluralStringResource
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

/** كارت الرصيد الرئيسي بتدرّج لون السمة المختارة مع ملخص الدخل/الصرف (v3.0.0). */
@Composable
fun HeroAccountCard(
    acc: Account,
    totals: AccountTotals,
    monthIn: Long,
    monthOut: Long,
    onEditBalance: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val gradient = androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(container, primary.copy(alpha = 0.28f))
    )
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(Modifier.fillMaxWidth().background(gradient).padding(18.dp)) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            accountDisplayName(acc),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "•••• ${acc.last4} · " + stringResource(
                                if (acc.isCredit) R.string.spent else R.string.remaining
                            ),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }
                    if (!acc.isCredit) {
                        TextButton(onClick = onEditBalance) {
                            Text(
                                stringResource(R.string.edit_balance),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                AnimatedAmount(
                    value = if (acc.isCredit) totals.out else totals.remaining(acc.openingBalance),
                    fontSize = 30.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column {
                            Text(
                                stringResource(R.string.income_this_month),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                            Text(
                                "+ ${egp(monthIn)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = primary
                            )
                        }
                    }
                    Box(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column {
                            Text(
                                stringResource(R.string.total_spent_label),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                            Text(
                                "− ${egp(monthOut)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Red
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OverviewSection(data: OverviewData?, onCategoryClick: (String) -> Unit = {}) {
    val today = LocalDate.now()
    SectionTitle(stringResource(R.string.tab_overview))
    if (data == null) {
        AppCard { Text(stringResource(R.string.overview_loading), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
        return
    }
    AppCard {
        Text(stringResource(R.string.total_spent_month, localizedMonthName(YearMonth.now())), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        AnimatedAmount(data.monthOut, 30.sp, color = MaterialTheme.colorScheme.primary)
        Text(pluralStringResource(R.plurals.movements_month_avg, data.count, data.count, egp(data.avg)))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatMini(stringResource(R.string.income_this_month), egp(data.monthIn), Modifier.weight(1f))
        StatMini(stringResource(R.string.net), egp(data.monthIn - data.monthOut), Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatMini(stringResource(R.string.today), egp(data.todayOut), Modifier.weight(1f))
        StatMini(stringResource(R.string.this_week), stringResource(R.string.week_spent_income, egp(data.weekOut), egp(data.weekIn)), Modifier.weight(1f))
    }
    Text(stringResource(R.string.week_range, data.weekStart.dayOfMonth, monthName(data.weekStart.monthValue), data.weekEnd.dayOfMonth, monthName(data.weekEnd.monthValue)),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), fontSize = 12.sp)
    // رسم بياني 7 أيام — أعمدة بتكبر بأنيميشن
    AppCard {
        Text(stringResource(R.string.last_7_days), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            data.weekBars.forEach { bar ->
                ChartBar(bar, bar.date == today)
            }
        }
    }
    // أكتر حاجة بتصرف عليها
    AppCard {
        Text(stringResource(R.string.month_breakdown_title), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        if (data.ranked.isEmpty() || data.monthOut <= 0L) {
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.no_expenses_this_month), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        } else {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(modifier = Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                    val slices = data.ranked.take(6)
                    val totalSlices = slices.sumOf { it.amount }.coerceAtLeast(1L)
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val strokeWidth = 22.dp.toPx()
                        var startAngle = -90f
                        slices.forEach { item ->
                            val sweep = (item.amount.toFloat() / totalSlices.toFloat()) * 360f
                            val visual = categoryVisual(item.category)
                            drawArc(
                                color = visual.color,
                                startAngle = startAngle,
                                sweepAngle = (sweep - 2f).coerceAtLeast(2f),
                                useCenter = false,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = strokeWidth,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Butt
                                )
                            )
                            startAngle += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(egp(data.monthOut), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        Text(
                            stringResource(R.string.total_spent_label),
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.ranked.take(5).forEach { (cat, amt, pct) ->
                        val visual = categoryVisual(cat)
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onCategoryClick(cat) }
                                .padding(vertical = 3.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(visual.color.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(visual.icon, contentDescription = null, tint = visual.color, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(displayCategory(cat), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                Text("${egp(amt)} · $pct%", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.tap_category_hint),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            )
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
                .background(if (isToday) Amber else MaterialTheme.colorScheme.primary)
        )
        Text(weekdayShort(bar.date), fontSize = 10.sp)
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
    var category by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }
    val suggestions = remember(usedCats) { (expenseCategories + usedCats).distinct() }

    SectionTitle(stringResource(R.string.monthly_budgets))
    Column {
        AppCard {
            Text(stringResource(R.string.budget_category_hint), fontSize = 13.sp)
            FlowRow { suggestions.forEach { Chip(displayCategory(it), category == it) { category = it } } }
            OutlinedTextField(value = displayCategory(category), onValueChange = { category = canonicalCategory(it) }, label = { Text(stringResource(R.string.category)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = limit, onValueChange = { limit = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(stringResource(R.string.monthly_limit_egp)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val l = parseMoneyToPiasters(limit)
                    if (category.isNotBlank() && l != null && l > 0) { vm.saveBudget(canonicalCategory(category), l); category = ""; limit = "" }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Green), modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.save_budget)) }
        }
        if (budgets.isEmpty()) {
            AppCard { Text(stringResource(R.string.no_budgets), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
        } else {
            budgets.forEach { b ->
                val spent = spentByCat[b.category] ?: 0L
                val pct = if (b.monthlyLimit > 0) spent.toDouble() / b.monthlyLimit.toDouble() else 0.0
                val remaining = b.monthlyLimit - spent
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(displayCategory(b.category), fontWeight = FontWeight.Bold)
                        IconButton(onClick = { vm.deleteBudget(b) }) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete)) }
                    }
                    Text("${egp(spent)} / ${egp(b.monthlyLimit)}")
                    AnimatedProgress(
                        target = pct.toFloat(),
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (pct >= 1) Red else if (pct >= 0.8) Amber else Green
                    )
                    when {
                        pct >= 1 -> Text(stringResource(R.string.over_budget, egp(-remaining)), color = Red, fontWeight = FontWeight.Bold)
                        pct >= 0.8 -> Text(stringResource(R.string.nearly_over_budget, egp(remaining)), color = Amber, fontWeight = FontWeight.Bold)
                        else -> Text(stringResource(R.string.amount_left, egp(remaining)), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
}

// ---------- Subscriptions ----------
@Composable
fun SubscriptionsSection(vm: ExpenseTrackerViewModel, subs: List<Subscription>, suggestions: List<SubscriptionSuggestion>) {
    var editing by remember { mutableStateOf<Subscription?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var prefill by remember { mutableStateOf<SubscriptionSuggestion?>(null) }
    val today = LocalDate.now()

    SectionTitle(stringResource(R.string.recurring_subscriptions))
    Column {
        Button(onClick = { prefill = null; editing = null; showForm = true }, colors = ButtonDefaults.buttonColors(containerColor = Green)) {
            Text(stringResource(R.string.add_subscription))
        }
        if (subs.isEmpty()) {
            AppCard { Text(stringResource(R.string.no_subscriptions), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
        } else {
            subs.forEach { s ->
                val next = parseDate(s.nextRenewalDate)
                val days = ChronoUnit.DAYS.between(today, next)
                val badge = when {
                    days < 0 -> stringResource(R.string.renewal_overdue)
                    days == 0L -> stringResource(R.string.renews_today)
                    days == 1L -> stringResource(R.string.renews_tomorrow)
                    else -> pluralStringResource(R.plurals.days_left, days.toInt(), days.toInt())
                }
                val badgeColor = if (days <= 7) Amber else Green
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(s.name, fontWeight = FontWeight.Bold)
                            Text("${egp(s.amount)} · ${stringResource(if (s.cycle == "monthly") R.string.monthly else R.string.yearly)}")
                            Text(stringResource(R.string.next_renewal, localizedDate(next)))
                            Text(badge, color = badgeColor, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            IconButton(onClick = { editing = s; showForm = true }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit)) }
                            IconButton(onClick = { vm.deleteSubscription(s) }) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete)) }
                        }
                    }
                }
            }
        }
        if (suggestions.isNotEmpty()) {
            AppCard {
                Text(stringResource(R.string.detected_subscriptions), fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.detected_subscriptions_desc), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                suggestions.forEach { sug ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(pluralStringResource(R.plurals.suggestion_line, sug.months.size, sug.name, egp(sug.amount), sug.months.size, sug.months.joinToString(", ")), modifier = Modifier.weight(1f))
                        Button(onClick = { prefill = sug; editing = null; showForm = true }, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text(stringResource(R.string.track)) }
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
        title = { Text(stringResource(if (existing != null) R.string.edit_subscription else R.string.new_subscription)) },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.subscription_name)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    amount, { amount = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.amount_egp)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row { Chip(stringResource(R.string.monthly), cycle == "monthly") { cycle = "monthly" }; Chip(stringResource(R.string.yearly), cycle == "yearly") { cycle = "yearly" } }
                DateField(nextRenewalLabel(), next) { next = it }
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
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } }
    )
}

// ---------- Compare ----------
@Composable
fun CompareSection(vm: ExpenseTrackerViewModel) {
    var monthA by remember { mutableStateOf(YearMonth.now().minusMonths(1)) }
    var monthB by remember { mutableStateOf(YearMonth.now()) }
    var result by remember { mutableStateOf<Triple<MonthSummary, MonthSummary, Map<String, Pair<Long, Long>>>?>(null) }
    val scope = rememberCoroutineScope()

    SectionTitle(stringResource(R.string.compare_months))
    Column {
        AppCard {
            MonthStepper(stringResource(R.string.first_month), monthA) { monthA = it }
            MonthStepper(stringResource(R.string.second_month), monthB) { monthB = it }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    // المقارنة من استعلامات SQL في الخلفية — مش مسح للحركات في الواجهة.
                    scope.launch { result = vm.compareMonths(monthA, monthB) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Green), modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.compare)) }
            result?.let { (a, b, table) ->
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(localizedMonthName(monthA), fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.spent_label, egp(a.totalOut))); Text(stringResource(R.string.income_label, egp(a.totalIn))); Text(stringResource(R.string.movements_label, a.count))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(localizedMonthName(monthB), fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.spent_label, egp(b.totalOut))); Text(stringResource(R.string.income_label, egp(b.totalIn))); Text(stringResource(R.string.movements_label, b.count))
                    }
                }
                val diff = b.totalOut - a.totalOut
                Spacer(Modifier.height(8.dp))
                val verdictBg = if (diff <= 0) Green else Red
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(verdictBg.copy(alpha = 0.15f)).padding(12.dp)) {
                    Text(
                        if (diff <= 0) stringResource(R.string.spent_less, egp(-diff), localizedMonthName(monthB), localizedMonthName(monthA))
                        else stringResource(R.string.spent_more, egp(diff), localizedMonthName(monthB), localizedMonthName(monthA)),
                        color = verdictBg, fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.compare_table_header, localizedMonthName(monthA), localizedMonthName(monthB)), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                table.entries.sortedByDescending { it.value.second + it.value.first }.forEach { (cat, ab) ->
                    val d = ab.second - ab.first
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(displayCategory(cat), modifier = Modifier.weight(1f))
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
            // الأسهم بتتقلب مع اتجاه اللغة: السابق/التالي عكس بعض في RTL و LTR
            val arabic = com.ahmed.expensetracker.AppLanguage.isArabic
            OutlinedButton(onClick = { onChange(value.minusMonths(1)) }) { Text(if (arabic) "›" else "‹") }
            Text(localizedMonthName(value), modifier = Modifier.padding(horizontal = 8.dp))
            OutlinedButton(onClick = { onChange(value.plusMonths(1)) }) { Text(if (arabic) "‹" else "›") }
        }
    }
}


/** "Next renewal" label without the date argument of R.string.next_renewal. */
@Composable
private fun nextRenewalLabel(): String =
    stringResource(R.string.next_renewal, "").trim().trimEnd(':').trim()

/**
 * Upcoming commitments summary for the Overview tab: next subscription
 * renewals (soonest first) plus the next installment due, if any.
 */
@Composable
fun UpcomingCommitmentsCard(subs: List<Subscription>, forecast: InstallmentForecast?) {
    SectionTitle(stringResource(R.string.upcoming_commitments))
    AppCard {
        val upcoming = remember(subs) {
            subs.sortedBy { parseDate(it.nextRenewalDate) }.take(3)
        }
        if (upcoming.isEmpty()) {
            Text(
                stringResource(R.string.no_upcoming_subscriptions),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        } else {
            upcoming.forEach { s ->
                Text(
                    stringResource(
                        R.string.subscription_renews,
                        s.name, egp(s.amount), localizedDate(parseDate(s.nextRenewalDate))
                    ),
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
        if (forecast?.nextItemName != null && forecast.nextDueDate != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(
                    R.string.next_installment_line,
                    forecast.nextItemName, egp(forecast.nextAmount), localizedDate(forecast.nextDueDate)
                ),
                fontWeight = FontWeight.Bold,
                color = Amber
            )
        }
    }
}
