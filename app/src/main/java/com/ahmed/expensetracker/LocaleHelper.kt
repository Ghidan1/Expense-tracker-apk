package com.ahmed.expensetracker

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import java.util.Locale

/**
 * In-app language (Arabic / English), independent of the device locale.
 *
 * The choice is persisted in SharedPreferences and applied by wrapping the
 * activity context (see MainActivity.attachBaseContext), so every
 * stringResource / getString resolves from values/ (English) or
 * values-ar/ (Arabic) and the layout direction flips RTL <-> LTR.
 *
 * Default: an existing install (database already present — i.e. an upgrade
 * from the Arabic-only versions) stays Arabic; a fresh install follows the
 * device language (Arabic devices -> Arabic, anything else -> English).
 * The resolved default is persisted on first launch so it never flips later.
 */
object AppLanguage {
    const val ARABIC = "ar"
    const val ENGLISH = "en"

    /** Language currently applied to the UI; set by [LocaleHelper.wrap]. */
    @Volatile
    var current: String = ARABIC

    val isArabic: Boolean get() = current == ARABIC
}

object LocaleHelper {
    const val PREFS = "expense_tracker_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun savedLanguage(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, null)
            ?.takeIf { it == AppLanguage.ARABIC || it == AppLanguage.ENGLISH }

    fun resolveLanguage(context: Context): String {
        savedLanguage(context)?.let { return it }
        // Upgrade from an Arabic-only version: keep Arabic exactly as before.
        val existingInstall = runCatching {
            context.getDatabasePath("expense_tracker.db").exists()
        }.getOrDefault(false)
        if (existingInstall) return AppLanguage.ARABIC
        val deviceLanguage = context.resources.configuration.locales[0]?.language
        return if (deviceLanguage == AppLanguage.ARABIC) AppLanguage.ARABIC else AppLanguage.ENGLISH
    }

    fun setLanguage(context: Context, language: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANGUAGE, language).apply()
        AppLanguage.current = language
    }

    /** Returns a context whose resources/layout direction use the chosen language. */
    fun wrap(context: Context): Context {
        val language = resolveLanguage(context)
        AppLanguage.current = language
        val locale = Locale(language)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }

    /**
     * Pushes the launcher shortcut with a label in the chosen language
     * (the static shortcut in shortcuts.xml follows the device locale;
     * this dynamic one with the same id follows the in-app choice).
     */
    fun updateShortcut(context: Context) {
        runCatching {
            val localized = wrap(context)
            val label = localized.getString(R.string.shortcut_add_expense)
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("open_add", "true")
            }
            val shortcut = ShortcutInfoCompat.Builder(context, "add_expense")
                .setShortLabel(label)
                .setLongLabel(label)
                .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(intent)
                .build()
            ShortcutManagerCompat.setDynamicShortcuts(context, listOf(shortcut))
        }
    }
}

/**
 * Money formatting per language: Arabic "1,234.50 ج.م", English "EGP 1,234.50".
 * Amounts are exact piasters; whole pounds show no decimals (as before).
 */
fun egp(piasters: Long): String {
    val pounds = piasters / 100.0
    val number = if (piasters % 100L == 0L) "%,.0f".format(Locale.US, pounds)
    else "%,.2f".format(Locale.US, pounds)
    return if (AppLanguage.isArabic) "$number ج.م" else "EGP $number"
}

/**
 * Display translation for values stored in the database.
 *
 * Stored data is never renamed/migrated: default categories and seed account
 * names keep their canonical Arabic form in the DB (so budgets, learned
 * rules and JSON export/import keep matching across languages), and only
 * their on-screen label is translated. Anything the user typed themselves
 * (custom categories, notes, merchant names, renamed accounts) is shown
 * exactly as stored, in both languages.
 */
private val categoryArabicToEnglish = mapOf(
    "أكل وشرب" to "Food & Drink",
    "مواصلات" to "Transport",
    "فواتير" to "Bills",
    "تسوق" to "Shopping",
    "ترفيه" to "Entertainment",
    "صحة" to "Health",
    "تعليم" to "Education",
    "شغل" to "Work",
    "أخرى" to "Other",
    "مرتب" to "Salary",
    "تحويل وارد" to "Incoming transfer",
    "سداد كارت" to "Card payment",
    "استرداد" to "Refund",
    "اشتراكات" to "Subscriptions",
    "تحويل داخلي" to "Internal transfer",
    "غير معروف" to "Unknown"
)
private val categoryEnglishToArabic = categoryArabicToEnglish.entries.associate { (ar, en) -> en to ar }

fun displayCategory(stored: String): String =
    if (AppLanguage.isArabic) categoryEnglishToArabic[stored] ?: stored
    else categoryArabicToEnglish[stored] ?: stored

/** Notes use the same known defaults (e.g. the SMS parser's "غير معروف"). */
fun displayNote(stored: String): String = displayCategory(stored)

/**
 * If [typed] is exactly a known default category in either language, returns
 * its canonical stored (Arabic) form so it matches existing data; otherwise
 * returns the text as typed (a genuine custom category).
 */
fun canonicalCategory(typed: String): String {
    val trimmed = typed.trim()
    return when {
        categoryArabicToEnglish.containsKey(trimmed) -> trimmed
        categoryEnglishToArabic.containsKey(trimmed) -> categoryEnglishToArabic.getValue(trimmed)
        else -> trimmed
    }
}

private val accountNameArabicToEnglish = mapOf(
    "حساب CIB" to "CIB Account",
    "كريديت كارد CIB" to "CIB Credit Card",
    "حساب البنك الأهلي" to "NBE Account",
    "حساب البنك الأهلي المصري" to "National Bank of Egypt Account"
)
private val accountNameEnglishToArabic =
    accountNameArabicToEnglish.entries.associate { (ar, en) -> en to ar }

/**
 * Seed/default account names are display-translated; user-renamed accounts
 * are shown as stored. Generic imported defaults like "حساب QNB" /
 * "حساب 1234" / "كريديت QNB" (Latin or numeric suffix only) also translate.
 */
fun displayAccountName(stored: String): String {
    if (AppLanguage.isArabic) return accountNameEnglishToArabic[stored] ?: stored
    accountNameArabicToEnglish[stored]?.let { return it }
    val latinOrDigits = Regex("[A-Za-z0-9 ]+")
    Regex("^حساب (.+)$").matchEntire(stored)?.groupValues?.get(1)?.let { suffix ->
        if (suffix.all { it.isDigit() }) return "Account $suffix"
        if (latinOrDigits.matches(suffix)) return "$suffix Account"
    }
    Regex("^(?:كريديت كارد|كريديت) (.+)$").matchEntire(stored)?.groupValues?.get(1)?.let { suffix ->
        if (latinOrDigits.matches(suffix)) return "$suffix Credit Card"
    }
    return stored
}
