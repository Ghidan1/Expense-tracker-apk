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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Work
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

val Green = Color(0xFF0A6E4E)
val GreenDark = Color(0xFF0F7A55)
val GreenBright = Color(0xFF3ECF9B)
val Amber = Color(0xFFC77400)
val AmberDark = Color(0xFFF0A63C)
val Red = Color(0xFFB3261E)

val CairoFont = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_bold, FontWeight.Bold)
)

/** Dawaya-style themes. WalletWise green remains the default identity. */
data class WalletTheme(
    val id: String,
    val arName: String,
    val enName: String,
    val primary: Color,
    val bright: Color,
    val soft: Color,
    val bg: Color
)

val WalletThemes = listOf(
    WalletTheme("walletwise", "سكينة المالية", "WalletWise", Green, GreenBright, Color(0xFFDFF0E8), Color(0xFFF4F6F2)),
    WalletTheme("ocean", "المحيطي", "Ocean", Color(0xFF0A4D7A), Color(0xFF1283C4), Color(0xFFE1F0F8), Color(0xFFF7FAFC)),
    WalletTheme("rose", "الورد والصنوبر", "Rosé Pine", Color(0xFFB23A5B), Color(0xFFD45D7E), Color(0xFFF9E3EA), Color(0xFFFCF6F7)),
    WalletTheme("violet", "صباح بنفسجي", "Violet Morning", Color(0xFF4B3F9E), Color(0xFF6C5CE7), Color(0xFFE6E2FA), Color(0xFFF7F6FC)),
    WalletTheme("buddy", "رفيق", "Buddy", Color(0xFF9A6200), Color(0xFFF0A63C), Color(0xFFFFF0D6), Color(0xFFFCFAF3)),
    WalletTheme("night", "ليل فلكي", "Night Sky", Color(0xFF23255E), Color(0xFF3D4099), Color(0xFFE0E1F2), Color(0xFFF4F5FA)),
    WalletTheme("candy", "حلوى", "Candy", Color(0xFF6A4AE0), Color(0xFF9B7BFF), Color(0xFFEBE4FF), Color(0xFFFAF8FF)),
    WalletTheme("breathe", "تنفّس", "Breathe", Color(0xFFC75B12), Color(0xFFF07818), Color(0xFFFBE7D6), Color(0xFFFCF8F3))
)

fun walletTheme(id: String?): WalletTheme =
    WalletThemes.firstOrNull { it.id == id } ?: WalletThemes[0]

fun lightScheme(theme: WalletTheme = WalletThemes[0]) = lightColorScheme(
    primary = theme.primary, secondary = Amber, error = Red,
    background = theme.bg, surface = Color.White,
    primaryContainer = theme.soft, onPrimaryContainer = theme.primary,
    onPrimary = Color.White, onBackground = Color(0xFF1A1A1A), onSurface = Color(0xFF1A1A1A)
)

fun darkScheme(theme: WalletTheme = WalletThemes[0]) = darkColorScheme(
    primary = theme.bright, secondary = AmberDark, error = Color(0xFFFF8A80),
    background = Color(0xFF0D120E), surface = Color(0xFF171E19),
    primaryContainer = theme.primary, onPrimaryContainer = Color.White,
    onPrimary = Color(0xFF06281C), onBackground = Color(0xFFE8EDE9), onSurface = Color(0xFFE8EDE9)
)

// ---------- Privacy mode (إخفاء الأرصدة والمبالغ في الواجهة) ----------
object PrivacyState {
    var hideAmounts by mutableStateOf(false)
}

// ---------- Formatting helpers ----------
// egp() itself lives in LocaleHelper.kt (language-aware: ج.م / EGP);
// when PrivacyState.hideAmounts is active, all UI amounts mask instantly.
fun egp(piasters: Long): String =
    if (PrivacyState.hideAmounts) {
        if (com.ahmed.expensetracker.AppLanguage.isArabic) "•••••• ج.م" else "EGP ••••••"
    } else {
        com.ahmed.expensetracker.egp(piasters)
    }

fun egpShort(piasters: Long): String = egp(piasters)

/** Localized date, e.g. "السبت 12 ديسمبر 2026" / "Saturday 12 December 2026". */
@androidx.compose.runtime.Composable
fun localizedDate(d: LocalDate): String {
    val weekdays = androidx.compose.ui.res.stringArrayResource(R.array.weekdays)
    val months = androidx.compose.ui.res.stringArrayResource(R.array.months)
    return "${weekdays[d.dayOfWeek.value % 7]} ${d.dayOfMonth} ${months[d.monthValue - 1]} ${d.year}"
}

@androidx.compose.runtime.Composable
fun localizedMonthName(ym: YearMonth): String {
    val months = androidx.compose.ui.res.stringArrayResource(R.array.months)
    return "${months[ym.monthValue - 1]} ${ym.year}"
}

@androidx.compose.runtime.Composable
fun dayHeading(d: LocalDate): String {
    val weekdays = androidx.compose.ui.res.stringArrayResource(R.array.weekdays)
    val months = androidx.compose.ui.res.stringArrayResource(R.array.months)
    return "${weekdays[d.dayOfWeek.value % 7]} ${d.dayOfMonth} ${months[d.monthValue - 1]}"
}

@androidx.compose.runtime.Composable
fun monthName(monthValue: Int): String =
    androidx.compose.ui.res.stringArrayResource(R.array.months)[monthValue - 1]

@androidx.compose.runtime.Composable
fun weekdayShort(d: LocalDate): String =
    androidx.compose.ui.res.stringArrayResource(R.array.weekdays_short)[d.dayOfWeek.value % 7]

fun parseDate(s: String): LocalDate = runCatching { LocalDate.parse(s) }.getOrElse { LocalDate.now() }

// Canonical stored category names (Arabic in the DB in both UI languages;
// displayCategory() translates the label). Never rename these — budgets,
// learned merchant rules and JSON files match on the stored value.
val expenseCategories = listOf("أكل وشرب", "مواصلات", "فواتير", "تسوق", "ترفيه", "صحة", "تعليم", "شغل", "أخرى")
val incomeCategories = listOf("مرتب", "تحويل وارد", "سداد كارت", "استرداد", "أخرى")

/** أيقونة ولون مميز لكل تصنيف في الحركات والرسم الدائري (v3.0.0). */
data class CategoryVisual(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val color: Color
)

fun categoryVisual(storedCategory: String): CategoryVisual = when (storedCategory) {
    "أكل وشرب" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.Restaurant, Color(0xFFFF8A3D))
    "مواصلات" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.DirectionsCar, Color(0xFF3FA9F5))
    "فواتير" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.Bolt, Color(0xFFF0A63C))
    "تسوق" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.ShoppingBag, Color(0xFFFF6B6B))
    "ترفيه" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.Movie, Color(0xFFA67BFF))
    "صحة" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.LocalHospital, Color(0xFF26C6DA))
    "تعليم" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.School, Color(0xFF5C7CFA))
    "شغل" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.Work, Color(0xFF78909C))
    "اشتراكات" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.Subscriptions, Color(0xFFEC407A))
    "مرتب" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.AccountBalanceWallet, Color(0xFF3ECF9B))
    "تحويل وارد" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.CallReceived, Color(0xFF3ECF9B))
    "تحويل داخلي" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.SwapHoriz, Color(0xFF3ECF9B))
    "سداد كارت" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.CreditCard, Color(0xFF29B6F6))
    "استرداد" -> CategoryVisual(androidx.compose.material.icons.Icons.Default.Replay, Color(0xFF66BB6A))
    else -> CategoryVisual(androidx.compose.material.icons.Icons.Default.Category, Color(0xFF8FA89B))
}
