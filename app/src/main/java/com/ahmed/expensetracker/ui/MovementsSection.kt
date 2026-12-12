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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MovementsHeader(
    vm: ExpenseTrackerViewModel,
    usedCats: List<String>,
    totalOut: Long,
    totalIn: Long,
    onSms: () -> Unit,
    onExportImport: () -> Unit
) {
    val query by vm.searchQuery.collectAsState()
    val dirFilter by vm.dirFilter.collectAsState()
    val period by vm.periodFilter.collectAsState()
    val catFilter by vm.catFilter.collectAsState()
    val fromDate by vm.fromDate.collectAsState()
    val toDate by vm.toDate.collectAsState()
    val cats = remember(usedCats) { listOf("كل التصنيفات") + usedCats }

    SectionTitle("الحركات")
    AppCard {
        OutlinedTextField(
            value = query, onValueChange = { vm.setSearchQuery(it) },
            label = { Text("البحث في الحركات") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        FlowRow {
            Chip("الكل", dirFilter == "all") { vm.setDirFilter("all") }
            Chip("مصروفات بس", dirFilter == "out") { vm.setDirFilter("out") }
            Chip("دخل بس", dirFilter == "in") { vm.setDirFilter("in") }
        }
        FlowRow {
            Chip("الكل", period == "all") { vm.setPeriodFilter("all") }
            Chip("النهارده", period == "today") { vm.setPeriodFilter("today") }
            Chip("الأسبوع ده", period == "week") { vm.setPeriodFilter("week") }
            Chip("الشهر ده", period == "month") { vm.setPeriodFilter("month") }
            Chip("فترة مخصصة", period == "custom") { vm.setPeriodFilter("custom") }
        }
        if (period == "custom") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { DateField("من", fromDate) { vm.setFromDate(it) } }
                Box(Modifier.weight(1f)) { DateField("إلى", toDate) { vm.setToDate(it) } }
            }
        }
        FlowRow { cats.forEach { Chip(it, catFilter == it) { vm.setCatFilter(it) } } }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Button(onClick = onSms, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text("📩 إضافة من رسالة") }
        OutlinedButton(onClick = onExportImport) { Text("تصدير / استيراد") }
    }
    Text("صرف: ${egp(totalOut)} · دخل: ${egp(totalIn)}", fontWeight = FontWeight.Bold)
}

/** صف حركة: سحب للحذف مع تراجع (Snackbar في الشاشة الرئيسية)، ودوس للتعديل. */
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
                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Color.White)
            }
        }
    ) {
        val (pressMod, pressSource) = rememberPressScale()
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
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
}
