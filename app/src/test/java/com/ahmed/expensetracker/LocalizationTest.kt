package com.ahmed.expensetracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Localization smoke checks for v2.3.0:
 * - values/strings.xml (English) and values-ar/strings.xml (Arabic) must
 *   have exactly the same key set (strings, plurals and string-arrays),
 *   so no UI text can silently fall back to the wrong language.
 * - Display translation of stored defaults (categories / seed accounts)
 *   and locale-aware money formatting.
 */
class LocalizationTest {

    private fun resFile(relative: String): File {
        val candidates = listOf(
            File("src/main/res/$relative"),
            File("app/src/main/res/$relative"),
            File("../app/src/main/res/$relative")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("strings file not found: $relative (cwd=${File(".").absolutePath})")
    }

    private fun keysOf(file: File): Set<String> {
        val text = file.readText()
        return Regex("""<(?:string|plurals|string-array)\s+name="([^"]+)"""")
            .findAll(text).map { it.groupValues[1] }.toSet()
    }

    @Test
    fun englishAndArabicStringKeysMatch() {
        val english = keysOf(resFile("values/strings.xml"))
        val arabic = keysOf(resFile("values-ar/strings.xml"))
        assertTrue("expected a full string table, got ${english.size}", english.size > 150)
        assertEquals(
            "missing in Arabic: ${english - arabic}; missing in English: ${arabic - english}",
            english, arabic
        )
    }

    @Test
    fun defaultCategoriesDisplayTranslateWithoutChangingStoredValue() {
        val previous = AppLanguage.current
        try {
            AppLanguage.current = AppLanguage.ENGLISH
            assertEquals("Food & Drink", displayCategory("أكل وشرب"))
            assertEquals("Other", displayCategory("أخرى"))
            assertEquals("Incoming transfer", displayCategory("تحويل وارد"))
            assertEquals("Unknown", displayNote("غير معروف"))
            // User-created categories are shown exactly as stored.
            assertEquals("قهوة مختصة", displayCategory("قهوة مختصة"))
            assertEquals("Coffee", displayCategory("Coffee"))
            // Typing a known default in English stores the canonical value.
            assertEquals("أكل وشرب", canonicalCategory("Food & Drink"))
            assertEquals("قهوة مختصة", canonicalCategory("قهوة مختصة"))

            AppLanguage.current = AppLanguage.ARABIC
            assertEquals("أكل وشرب", displayCategory("أكل وشرب"))
            assertEquals("أكل وشرب", displayCategory("Food & Drink"))
            assertEquals("Coffee", displayCategory("Coffee"))
        } finally {
            AppLanguage.current = previous
        }
    }

    @Test
    fun seedAccountNamesDisplayTranslate() {
        val previous = AppLanguage.current
        try {
            AppLanguage.current = AppLanguage.ENGLISH
            assertEquals("CIB Account", displayAccountName("حساب CIB"))
            assertEquals("CIB Credit Card", displayAccountName("كريديت كارد CIB"))
            assertEquals("NBE Account", displayAccountName("حساب البنك الأهلي"))
            assertEquals("QNB Account", displayAccountName("حساب QNB"))
            assertEquals("Account 1234", displayAccountName("حساب 1234"))
            // Renamed accounts stay exactly as the user wrote them.
            assertEquals("حساب الشغل", displayAccountName("حساب الشغل"))

            AppLanguage.current = AppLanguage.ARABIC
            assertEquals("حساب CIB", displayAccountName("حساب CIB"))
            assertEquals("حساب CIB", displayAccountName("CIB Account"))
        } finally {
            AppLanguage.current = previous
        }
    }

    @Test
    fun moneyFormatsPerLanguageWithExactAmounts() {
        val previous = AppLanguage.current
        try {
            AppLanguage.current = AppLanguage.ARABIC
            assertEquals("1,234 ج.م", egp(123_400))
            assertEquals("1,234.50 ج.م", egp(123_450))
            assertEquals("0 ج.م", egp(0))

            AppLanguage.current = AppLanguage.ENGLISH
            assertEquals("EGP 1,234", egp(123_400))
            assertEquals("EGP 1,234.50", egp(123_450))
            assertEquals("EGP 0", egp(0))
        } finally {
            AppLanguage.current = previous
        }
    }
}
