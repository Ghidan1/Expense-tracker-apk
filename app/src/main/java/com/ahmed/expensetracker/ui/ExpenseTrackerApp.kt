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

// ---------- Theme ----------
private val Green = Color(0xFF0A6E4E)
private val GreenDark = Color(0xFF0F7A55)
private val GreenBright = Color(0xFF3ECF9B)
private val Amber = Color(0xFFC77400)
private val AmberDark = Color(0xFFF0A63C)
private val Red = Color(0xFFB3261E)

private val CairoFont = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_bold, FontWeight.Bold)
)

private fun lightScheme() = lightColorScheme(
    primary = Green, secondary = Amber, error = Red,
    background = Color(0xFFF4F6F2), surface = Color.White,
    onPrimary = Color.White, onBackground = Color(0xFF1A1A1A), onSurface = Color(0xFF1A1A1A)
)

private fun darkScheme() = darkColorScheme(
    primary = GreenBright, secondary = AmberDark, error = Color(0xFFFF8A80),
    background = Color(0xFF0D120E), surface = Color(0xFF171E19),
    onPrimary = Color(0xFF06281C), onBackground = Color(0xFFE8EDE9), onSurface = Color(0xFFE8EDE9)
)

// ---------- Formatting helpers ----------
fun egp(v: Double): String {
    val abs = kotlin.math.abs(v)
    return if (abs == kotlin.math.floor(abs)) "%,.0f ج.م".format(Locale.US, v)
    else "%,.2f ج.م".format(Locale.US, v)
}

fun egpShort(v: Double): String = egp(v)

private val arabicWeekdays = arrayOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
private val arabicMonths = arrayOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
)

fun arabicDate(d: LocalDate): String = "${arabicWeekdays[d.dayOfWeek.value % 7]} ${d.dayOfMonth} ${arabicMonths[d.monthValue - 1]} ${d.year}"
fun arabicMonthName(ym: YearMonth): String = "${arabicMonths[ym.monthValue - 1]} ${ym.year}"
fun dayHeading(d: LocalDate): String = "${arabicWeekdays[d.dayOfWeek.value % 7]} ${d.dayOfMonth} ${arabicMonths[d.monthValue - 1]}"

fun parseDate(s: String): LocalDate = runCatching { LocalDate.parse(s) }.getOrElse { LocalDate.now() }

val expenseCategories = listOf("أكل وشرب", "مواصلات", "فواتير", "تسوق", "ترفيه", "صحة", "تعليم", "شغل", "أخرى")
val incomeCategories = listOf("مرتب", "تحويل وارد", "سداد كارت", "استرداد", "أخرى")

// ---------- Motion helpers ----------

/**
 * ضغطة مرنة: الكارت بيصغّر شوية وانت دايس عليه ويرجع — لازم نفس الـ InteractionSource
 * يتبعت للـ clickable عشان يعرف حالة الضغط.
 */
@Composable
fun rememberPressScale(): Pair<Modifier, MutableInteractionSource> {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(140, easing = FastOutSlowInEasing),
        label = "pressScale"
    )
    return Modifier.graphicsLayer { scaleX = scale; scaleY = scale } to source
}

/** رقم متحرك: بيعدّ من القيمة القديمة للجديدة بدل ما يتغير فجأة. */
@Composable
fun AnimatedAmount(
    value: Double,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = Color.Unspecified,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = value.toFloat(),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "amount"
    )
    Text(egp(animated.toDouble()), fontSize = fontSize, fontWeight = fontWeight, color = color, modifier = modifier)
}

/** شريط تقدّم متحرك بدل القفز الفوري. */
@Composable
fun AnimatedProgress(
    target: Float,
    modifier: Modifier = Modifier,
    color: Color = Green
) {
    val progress by animateFloatAsState(
        targetValue = target.coerceIn(0f, 1f),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "progress"
    )
    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier,
        color = color,
        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    )
}

/**
 * دخول لطيف للعنصر أول مرة يظهر — شفافية + انزلاق خفيف.
 * الـ seen set بتمنع إعادة الحركة كل مرة العنصر يرجع يظهر من السكرول.
 */
@Composable
fun Modifier.enterOnce(seen: MutableSet<Any>, key: Any): Modifier {
    val isNew = remember(key) { seen.add(key) }
    val alpha = remember(key) { Animatable(if (isNew) 0f else 1f) }
    val offsetY = remember(key) { Animatable(if (isNew) 24f else 0f) }
    LaunchedEffect(key) {
        if (isNew) {
            launch { alpha.animateTo(1f, tween(350, easing = FastOutSlowInEasing)) }
            launch { offsetY.animateTo(0f, tween(350, easing = FastOutSlowInEasing)) }
        }
    }
    return graphicsLayer { this.alpha = alpha.value; translationY = offsetY.value }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
}

/** عنوان قسم قابل للطي مع سهم بيلف. */
@Composable
fun CollapsibleSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "chevron"
    )
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 4.dp)
            .clickable { onToggle() },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Icon(
            Icons.Default.KeyboardArrowDown,
            contentDescription = if (expanded) "طي" else "فتح",
            modifier = Modifier.graphicsLayer { rotationZ = rotation }
        )
    }
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(animationSpec = tween(300, easing = FastOutSlowInEasing)) + fadeIn(tween(250)),
        exit = shrinkVertically(animationSpec = tween(300, easing = FastOutSlowInEasing)) + fadeOut(tween(200))
    ) {
        Column { content() }
    }
}

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) { Column(Modifier.padding(16.dp)) { content() } }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Green, selectedLabelColor = Color.White,
            containerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier.padding(end = 6.dp, bottom = 6.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(items: List<String>, selected: String, onSelect: (String) -> Unit) {
    FlowRow { items.forEach { Chip(it, it == selected) { onSelect(it) } } }
}

@Composable
fun DateField(label: String, date: LocalDate, maxToday: Boolean = false, onPick: (LocalDate) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { show = true }, modifier = Modifier.fillMaxWidth()) {
        Text("$label: ${arabicDate(date)}")
    }
    if (show) DatePickerModal(date, maxToday, onPick) { show = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerModal(initial: LocalDate, maxToday: Boolean, onPick: (LocalDate) -> Unit, onClose: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.toEpochDay() * 86400000L
    )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    val d = LocalDate.ofEpochDay(it / 86400000L)
                    val picked = if (maxToday && d.isAfter(LocalDate.now())) LocalDate.now() else d
                    onPick(picked)
                }
                onClose()
            }) { Text("اختيار") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    ) { DatePicker(state = state) }
}

fun readTextFromUri(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
}.getOrNull()

fun writeTextToUri(context: Context, uri: Uri, text: String) {
    runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
    }
}

// ---------- Main app ----------
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ExpenseTrackerApp(vm: ExpenseTrackerViewModel) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("expense_tracker_prefs", Context.MODE_PRIVATE) }
    val dark by vm.isDarkTheme.collectAsState()
    LaunchedEffect(Unit) {
        vm.isDarkTheme.value = prefs.getBoolean("dark_theme", false)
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
    val overview by vm.overview.collectAsState()
    val filtered by vm.filteredMovements.collectAsState()
    val today = LocalDate.now()
    // عناصر دخلت قبل كده — عشان حركة الدخول متتكررش مع السكرول.
    val seenKeys = remember { mutableSetOf<Any>() }

    var showAdd by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var deletingExpense by remember { mutableStateOf<Expense?>(null) }
    var showSms by remember { mutableStateOf(false) }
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
            Scaffold(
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
                    // Header: التاريخ + تبديل الثيم
                    item(key = "header") {
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("متتبع المصاريف", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                                Text(arabicDate(today), color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                            }
                            OutlinedButton(onClick = {
                                val nd = !dark
                                vm.isDarkTheme.value = nd
                                prefs.edit().putBoolean("dark_theme", nd).apply()
                            }) { Text(if (dark) "☀ فاتح" else "🌙 داكن") }
                        }
                    }
                    // حسابات — كروت صغيرة، 2 جنب بعض زي نسخة المكتبة
                    item(key = "accounts") {
                        SectionTitle("الحسابات")
                        AccountsGrid(accounts, selectedId, totals, vm, seenKeys, onEditBalance = { showBalance = true })
                    }
                    // تبويبات
                    item(key = "tabs") {
                        Row(Modifier.padding(top = 8.dp)) {
                            Chip("المصاريف والحركات", tab == HomeTab.EXPENSES) { vm.homeTab.value = HomeTab.EXPENSES }
                            if (selected?.id == SeedData.CREDIT_CARD_ID) {
                                Chip("الأقساط", tab == HomeTab.INSTALLMENTS) { vm.homeTab.value = HomeTab.INSTALLMENTS }
                            }
                        }
                    }
                    if (tab == HomeTab.INSTALLMENTS && selected?.id == SeedData.CREDIT_CARD_ID) {
                        item(key = "installments") { InstallmentsSection(installments, vm, seenKeys) }
                    } else {
                        selected?.let { acc ->
                            val accTotals = totals[acc.id] ?: AccountTotals(0.0, 0.0)
                            item(key = "balance") { BalanceStrip(acc, accTotals, onEditBalance = { showBalance = true }) }
                            item(key = "overview") { OverviewSection(overview) }
                            item(key = "budgets") { BudgetsSection(vm, expenses, budgets) }
                            item(key = "subscriptions") { SubscriptionsSection(vm, subscriptions, suggestions) }
                            item(key = "compare") { CompareSection(vm, expenses) }
                            item(key = "movements-head") {
                                MovementsHeader(
                                    vm = vm, expenses = expenses,
                                    totalOut = filtered.totalOut, totalIn = filtered.totalIn,
                                    onSms = { showSms = true },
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
                                            onDelete = { deletingExpense = it }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (showAdd || editingExpense != null) {
                val usedCats = remember(expenses) { expenses.map { it.category }.distinct() }
                AddEditExpenseDialog(vm = vm, existing = editingExpense, accounts = accounts, selectedId = selectedId, usedCats = usedCats) {
                    showAdd = false; editingExpense = null
                }
            }
            if (showSms) SmsImportDialog(vm) { showSms = false }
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

// ---------- الحسابات: كروت صغيرة 2 جنب بعض ----------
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
                    totals = totals[acc.id] ?: AccountTotals(0.0, 0.0),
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
                        target = if (data.monthOut > 0) (amt / data.monthOut).toFloat() else 0f,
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
fun BudgetsSection(vm: ExpenseTrackerViewModel, expenses: List<Expense>, budgets: List<Budget>) {
    var expanded by remember { mutableStateOf(true) }
    var category by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }
    val monthPrefix = LocalDate.now().toString().substring(0, 7)
    // الإنفاق لكل تصنيف في الشهر — بيتحسب مرة واحدة بس لما الحركات أو الميزانيات تتغير.
    val spentByCat = remember(expenses, monthPrefix) {
        expenses.filter { it.date.startsWith(monthPrefix) && it.direction == "out" }
            .groupBy { it.category }
            .mapValues { it.value.sumOf { e -> e.amount } }
    }
    val usedCats = remember(expenses) { expenses.map { it.category }.distinct() }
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
                    val l = limit.toDoubleOrNull()
                    if (category.isNotBlank() && l != null && l > 0) { vm.saveBudget(category.trim(), l); category = ""; limit = "" }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Green), modifier = Modifier.fillMaxWidth()
            ) { Text("حفظ الميزانية") }
        }
        if (budgets.isEmpty()) {
            AppCard { Text("لسه محددتش أي ميزانية للشهر ده — ضيف أول ميزانية من فوق.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
        } else {
            budgets.forEach { b ->
                val spent = spentByCat[b.category] ?: 0.0
                val pct = if (b.monthlyLimit > 0) spent / b.monthlyLimit else 0.0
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
    var amount by remember { mutableStateOf(existing?.amount?.toString() ?: prefill?.amount?.toString() ?: "") }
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
                val a = amount.toDoubleOrNull()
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
fun CompareSection(vm: ExpenseTrackerViewModel, expenses: List<Expense>) {
    var expanded by remember { mutableStateOf(true) }
    var monthA by remember { mutableStateOf(YearMonth.now().minusMonths(1)) }
    var monthB by remember { mutableStateOf(YearMonth.now()) }
    var result by remember { mutableStateOf<Triple<MonthSummary, MonthSummary, Map<String, Pair<Double, Double>>>?>(null) }

    CollapsibleSection("مقارنة شهر بشهر", expanded, { expanded = !expanded }) {
        AppCard {
            MonthStepper("الشهر الأول", monthA) { monthA = it }
            MonthStepper("الشهر التاني", monthB) { monthB = it }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    // نحسب من الحركات المحمّلة للحساب الحالي — مرة واحدة عند الضغط على "قارن".
                    fun summary(ym: YearMonth): MonthSummary {
                        val list = expenses.filter { it.date.startsWith(ym.toString()) }
                        val out = list.filter { it.direction == "out" }.sumOf { it.amount }
                        val inn = list.filter { it.direction == "in" }.sumOf { it.amount }
                        return MonthSummary(out, inn, inn - out, list.size, null, 0.0)
                    }
                    val cats = expenses.filter { it.date.startsWith(monthA.toString()) || it.date.startsWith(monthB.toString()) }
                        .filter { it.direction == "out" }.map { it.category }.distinct()
                    val table = cats.associateWith { c ->
                        val a = expenses.filter { it.date.startsWith(monthA.toString()) && it.category == c && it.direction == "out" }.sumOf { it.amount }
                        val b = expenses.filter { it.date.startsWith(monthB.toString()) && it.category == c && it.direction == "out" }.sumOf { it.amount }
                        a to b
                    }
                    result = Triple(summary(monthA), summary(monthB), table)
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
@Composable
fun MovementsHeader(
    vm: ExpenseTrackerViewModel,
    expenses: List<Expense>,
    totalOut: Double,
    totalIn: Double,
    onSms: () -> Unit,
    onExportImport: () -> Unit
) {
    val query by vm.searchQuery.collectAsState()
    val dirFilter by vm.dirFilter.collectAsState()
    val period by vm.periodFilter.collectAsState()
    val catFilter by vm.catFilter.collectAsState()
    val fromDate by vm.fromDate.collectAsState()
    val toDate by vm.toDate.collectAsState()
    val cats = remember(expenses) { listOf("كل التصنيفات") + expenses.map { it.category }.distinct() }

    SectionTitle("الحركات")
    AppCard {
        OutlinedTextField(
            value = query, onValueChange = { vm.searchQuery.value = it },
            label = { Text("البحث في الحركات") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        FlowRow {
            Chip("الكل", dirFilter == "all") { vm.dirFilter.value = "all" }
            Chip("مصروفات بس", dirFilter == "out") { vm.dirFilter.value = "out" }
            Chip("دخل بس", dirFilter == "in") { vm.dirFilter.value = "in" }
        }
        FlowRow {
            Chip("الكل", period == "all") { vm.periodFilter.value = "all" }
            Chip("النهارده", period == "today") { vm.periodFilter.value = "today" }
            Chip("الأسبوع ده", period == "week") { vm.periodFilter.value = "week" }
            Chip("الشهر ده", period == "month") { vm.periodFilter.value = "month" }
            Chip("فترة مخصصة", period == "custom") { vm.periodFilter.value = "custom" }
        }
        if (period == "custom") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { DateField("من", fromDate) { vm.fromDate.value = it } }
                Box(Modifier.weight(1f)) { DateField("إلى", toDate) { vm.toDate.value = it } }
            }
        }
        FlowRow { cats.forEach { Chip(it, catFilter == it) { vm.catFilter.value = it } } }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Button(onClick = onSms, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text("لصق رسايل SMS") }
        OutlinedButton(onClick = onExportImport) { Text("تصدير / استيراد") }
    }
    Text("صرف: ${egp(totalOut)} · دخل: ${egp(totalIn)}", fontWeight = FontWeight.Bold)
}

@Composable
fun MovementRowCard(
    e: Expense,
    seenKeys: MutableSet<Any>,
    modifier: Modifier = Modifier,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    val (pressMod, pressSource) = rememberPressScale()
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)
            .enterOnce(seenKeys, "row:${e.id}")
            .then(pressMod)
            .clickable(interactionSource = pressSource, indication = null) { onEdit(e) },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.note.ifBlank { e.category }, fontWeight = FontWeight.Bold)
                Text("${e.category}${if (e.time.isNotBlank()) " · ${e.time}" else ""}${if (e.reference.isNotBlank()) " · مرجع ${e.reference}" else ""}",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), fontSize = 13.sp)
            }
            Text(
                (if (e.direction == "out") "− " else "+ ") + egp(e.amount),
                color = if (e.direction == "out") Red else Green, fontWeight = FontWeight.Bold
            )
            Column {
                IconButton(onClick = { onEdit(e) }) { Icon(Icons.Default.Edit, contentDescription = "تعديل") }
                IconButton(onClick = { onDelete(e) }) { Icon(Icons.Default.Delete, contentDescription = "حذف") }
            }
        }
    }
}

// ---------- Installments ----------
@Composable
fun InstallmentsSection(list: List<Installment>, vm: ExpenseTrackerViewModel, seenKeys: MutableSet<Any>) {
    val creditList = list.filter { it.accountId == SeedData.CREDIT_CARD_ID }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Installment?>(null) }
    var deleting by remember { mutableStateOf<Installment?>(null) }

    val totals = remember(creditList) {
        val monthly = creditList.filter { !it.isDone }.sumOf { it.monthlyAmount }
        val remaining = creditList.sumOf { it.remainingAmount }
        val paid = creditList.sumOf { it.paidAmount }
        val all = creditList.sumOf { it.totalAmount }
        val active = creditList.count { !it.isDone }
        val done = creditList.count { it.isDone }
        val pct = if (all > 0) paid / all else 0.0
        arrayOf(monthly, remaining, paid, all, active.toDouble(), done.toDouble(), pct)
    }
    val totalMonthly = totals[0]
    val totalRemaining = totals[1]
    val totalPaid = totals[2]
    val totalAll = totals[3]
    val active = totals[4].toInt()
    val done = totals[5].toInt()
    val pct = totals[6]

    SectionTitle("الأقساط — كريديت •••• 7900")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatMini("مجموع القسط الشهري", egp(totalMonthly), Modifier.weight(1f))
        StatMini("إجمالي المتبقي", egp(totalRemaining), Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatMini("اللي اتدفع لحد دلوقتي", "${egp(totalPaid)}\nمن ${egp(totalAll)}", Modifier.weight(1f))
        StatMini("نسبة السداد الكلية", "${(pct * 100).toInt()}%", Modifier.weight(1f))
    }
    AnimatedProgress(
        target = pct.toFloat(),
        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
    )
    Text("$active قسط شغال / $done خلص", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
    Spacer(Modifier.height(8.dp))
    Button(onClick = { editing = null; showForm = true }, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text("+ قسط جديد") }
    if (creditList.isEmpty()) {
        AppCard { Text("لسه مفيش أقساط — ضيف أول قسط من زر +.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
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
                    Text(if (inst.isDone) "خلص ✓" else "شغال", color = if (inst.isDone) Green else Amber, fontWeight = FontWeight.Bold)
                }
                if (inst.note.isNotBlank()) Text(inst.note, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                Text("القسط الشهري: ${egp(inst.monthlyAmount)} · الإجمالي: ${egp(inst.totalAmount)}")
                Text("أول قسط: ${arabicDate(parseDate(inst.firstInstallmentDate))}")
                Text("اتدفع ${inst.monthsPaid} من ${inst.totalMonths} شهر (${egp(inst.paidAmount)}) · فاضل ${inst.remainingMonths} شهر (${egp(inst.remainingAmount)})")
                Text("القسط الجاي: ${arabicDate(parseDate(vm.nextInstallmentDate(inst)))}")
                AnimatedProgress(
                    target = inst.progress,
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = if (inst.isDone) Green else Amber
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!inst.isDone) {
                        Button(onClick = { vm.markInstallmentPaid(inst) }, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text("دفعت قسط الشهر ده") }
                    }
                    OutlinedButton(onClick = { editing = inst; showForm = true }) { Text("تعديل") }
                    TextButton(onClick = { deleting = inst }) { Text("حذف", color = Red) }
                }
            }
        }
        }
    }
    if (showForm) InstallmentDialog(vm = vm, existing = editing) { showForm = false; editing = null }
    deleting?.let { inst ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("حذف القسط؟") },
            text = { Text("هتحذف قسط \"${inst.itemName}\" نهائيًا ومش هتقدر ترجّعه.") },
            confirmButton = { TextButton(onClick = { vm.deleteInstallment(inst); deleting = null }) { Text("حذف", color = Red) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("تراجع") } }
        )
    }
}

@Composable
fun InstallmentDialog(vm: ExpenseTrackerViewModel, existing: Installment?, onClose: () -> Unit) {
    var name by remember { mutableStateOf(existing?.itemName ?: "") }
    var monthly by remember { mutableStateOf(existing?.monthlyAmount?.toString() ?: "") }
    var months by remember { mutableStateOf(existing?.totalMonths?.toString() ?: "") }
    var paid by remember { mutableStateOf(existing?.monthsPaid?.toString() ?: "0") }
    var first by remember { mutableStateOf(parseDate(existing?.firstInstallmentDate ?: LocalDate.now().toString())) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    val total = (monthly.toDoubleOrNull() ?: 0.0) * (months.toIntOrNull() ?: 0)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (existing != null) "تعديل القسط" else "قسط جديد") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("اسم الحاجة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(monthly, { monthly = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("القسط الشهري (ج.م)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(months, { months = it.filter { c -> c.isDigit() } }, label = { Text("عدد الشهور الكلي") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(paid, { paid = it.filter { c -> c.isDigit() } }, label = { Text("دفعت كام شهر لحد دلوقتي؟") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                DateField("تاريخ أول قسط", first) { first = it }
                OutlinedTextField(note, { note = it }, label = { Text("ملحوظة (اختياري)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("إجمالي سعر الحاجة بالتقسيط: ${egp(total)}", fontWeight = FontWeight.Bold, color = Amber)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val m = monthly.toDoubleOrNull(); val n = months.toIntOrNull()
                if (name.isNotBlank() && m != null && m > 0 && n != null && n > 0) {
                    val p = (paid.toIntOrNull() ?: 0).coerceIn(0, n)
                    if (existing != null) vm.updateInstallment(existing.copy(itemName = name.trim(), monthlyAmount = m, totalMonths = n, monthsPaid = p, firstInstallmentDate = first.toString(), note = note.trim()))
                    else vm.addInstallment(Installment(accountId = SeedData.CREDIT_CARD_ID, itemName = name.trim(), monthlyAmount = m, totalMonths = n, monthsPaid = p, firstInstallmentDate = first.toString(), note = note.trim()))
                    onClose()
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

// ---------- Add / edit movement ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseDialog(vm: ExpenseTrackerViewModel, existing: Expense?, accounts: List<Account>, selectedId: Long, usedCats: List<String>, onClose: () -> Unit) {
    var accountId by remember { mutableStateOf(existing?.accountId ?: selectedId) }
    var direction by remember { mutableStateOf(existing?.direction ?: "out") }
    var amount by remember { mutableStateOf(existing?.amount?.toString() ?: "") }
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
                val a = amount.toDoubleOrNull()
                val cat = if (showCustomCat) customCat.trim() else category.trim()
                when {
                    a == null || a <= 0 -> error = "اكتب مبلغ صحيح أكبر من صفر."
                    cat.isBlank() -> error = "اختار تصنيف أو اكتب تصنيف جديد."
                    else -> {
                        if (existing != null) vm.updateExpense(existing.copy(accountId = accountId, amount = a, direction = direction, category = cat, note = note.trim(), date = date.toString()))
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
    var balance by remember { mutableStateOf(account.openingBalance.toString()) }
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
                balance.toDoubleOrNull()?.let { vm.updateOpeningBalance(account, it) }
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
        pendingExport = false; vm.exportJson.value = null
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
