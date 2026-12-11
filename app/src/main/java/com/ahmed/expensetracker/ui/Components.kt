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
    value: Long,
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
    Text(egp(animated.roundToLong()), fontSize = fontSize, fontWeight = fontWeight, color = color, modifier = modifier)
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
