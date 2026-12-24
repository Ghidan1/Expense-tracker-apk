package com.ahmed.expensetracker.ui

import androidx.compose.ui.res.stringResource
import com.ahmed.expensetracker.displayCategory
import com.ahmed.expensetracker.displayNote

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
fun MovementsHeader(
    vm: ExpenseTrackerViewModel,
    usedCats: List<String>,
    totalOut: Long,
    totalIn: Long,
    onSms: () -> Unit,
    onExportImport: () -> Unit,
    filtersExpanded: Boolean,
    onToggleFilters: () -> Unit
) {
    val query by vm.searchQuery.collectAsState()
    val dirFilter by vm.dirFilter.collectAsState()
    val period by vm.periodFilter.collectAsState()
    val catFilter by vm.catFilter.collectAsState()
    val fromDate by vm.fromDate.collectAsState()
    val toDate by vm.toDate.collectAsState()
    val cats = remember(usedCats) { listOf("") + usedCats } // "" = all categories

    // ملخص الفلاتر النشطة — بيظهر في الهيدر المقفول عشان يبقى واضح إن فيه تصفية شغالة
    val summaryParts = mutableListOf<String>()
    if (query.isNotBlank()) summaryParts += "\u00AB$query\u00BB"
    if (dirFilter == "out") summaryParts += stringResource(R.string.filter_expenses)
    if (dirFilter == "in") summaryParts += stringResource(R.string.filter_income)
    if (dirFilter == "transfer") summaryParts += stringResource(R.string.filter_transfers)
    when (period) {
        "today" -> summaryParts += stringResource(R.string.today)
        "week" -> summaryParts += stringResource(R.string.this_week)
        "month" -> summaryParts += stringResource(R.string.period_month)
        "custom" -> summaryParts += stringResource(R.string.period_custom)
    }
    if (catFilter.isNotEmpty()) summaryParts += displayCategory(catFilter)
    val filtersActive = summaryParts.isNotEmpty()
    val chevronRotation by animateFloatAsState(
        targetValue = if (filtersExpanded) 180f else 0f,
        animationSpec = tween(250), label = "filtersChevron"
    )

    AppCard {
        Row(
            Modifier.fillMaxWidth().clickable { onToggleFilters() }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Search, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.search_and_filters),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (filtersActive) summaryParts.joinToString(" · ")
                    else stringResource(R.string.filters_summary_all),
                    color = if (filtersActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    fontWeight = if (filtersActive) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 13.sp
                )
            }
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(
                    if (filtersExpanded) R.string.collapse_filters else R.string.expand_filters
                ),
                modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
        AnimatedVisibility(
            visible = filtersExpanded,
            enter = expandVertically(tween(250)) + fadeIn(tween(250)),
            exit = shrinkVertically(tween(250)) + fadeOut(tween(200))
        ) {
          Column {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
            value = query, onValueChange = { vm.setSearchQuery(it) },
            label = { Text(stringResource(R.string.search_movements)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        FlowRow {
            Chip(stringResource(R.string.filter_all), dirFilter == "all") { vm.setDirFilter("all") }
            Chip(stringResource(R.string.filter_expenses), dirFilter == "out") { vm.setDirFilter("out") }
            Chip(stringResource(R.string.filter_income), dirFilter == "in") { vm.setDirFilter("in") }
            Chip(stringResource(R.string.filter_transfers), dirFilter == "transfer") { vm.setDirFilter("transfer") }
        }
        FlowRow {
            Chip(stringResource(R.string.filter_all), period == "all") { vm.setPeriodFilter("all") }
            Chip(stringResource(R.string.today), period == "today") { vm.setPeriodFilter("today") }
            Chip(stringResource(R.string.this_week), period == "week") { vm.setPeriodFilter("week") }
            Chip(stringResource(R.string.period_month), period == "month") { vm.setPeriodFilter("month") }
            Chip(stringResource(R.string.period_custom), period == "custom") { vm.setPeriodFilter("custom") }
        }
        if (period == "custom") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { DateField(stringResource(R.string.from_date), fromDate) { vm.setFromDate(it) } }
                Box(Modifier.weight(1f)) { DateField(stringResource(R.string.to_date), toDate) { vm.setToDate(it) } }
            }
        }
            FlowRow { cats.forEach { Chip(if (it.isEmpty()) stringResource(R.string.all_categories) else displayCategory(it), catFilter == it) { vm.setCatFilter(it) } } }
          }
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Button(onClick = onSms, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) { Text(stringResource(R.string.add_from_message)) }
        OutlinedButton(onClick = onExportImport) { Text(stringResource(R.string.export_import)) }
    }
    Text(stringResource(R.string.movements_totals, egp(totalOut), egp(totalIn)), fontWeight = FontWeight.Bold)
}

/** صف حركة: أيقونة تصنيف ملونة + سحب للحذف مع تراجع + دوس للتعديل. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementRowCard(
    e: Expense,
    seenKeys: MutableSet<Any>,
    modifier: Modifier = Modifier,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
    onSwipeDelete: (Expense) -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onSwipeDelete(e)
            false // الصف بيختفي من قاعدة البيانات؛ التراجع بيرجّعه بنفس الـ id
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        modifier = modifier,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Red.copy(alpha = 0.9f))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete), tint = Color.White)
            }
        }
    ) {
        val (pressMod, pressSource) = rememberPressScale()
        val visual = categoryVisual(e.category)
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .enterOnce(seenKeys, "row:${e.id}")
                .then(pressMod)
                .clickable(interactionSource = pressSource, indication = null) { onEdit(e) },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 12.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(visual.color.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        visual.icon,
                        contentDescription = null,
                        tint = visual.color,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (e.note.isBlank()) displayCategory(e.category) else displayNote(e.note),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        "${displayCategory(e.category)}${if (e.time.isNotBlank()) " · ${e.time}" else ""}${if (e.reference.isNotBlank()) " · " + stringResource(R.string.reference, e.reference) else ""}",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        (if (e.direction == "out") "− " else "+ ") + egp(e.amount),
                        color = if (e.direction == "out") Red else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Row {
                        IconButton(onClick = { onEdit(e) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit), modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onDelete(e) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
