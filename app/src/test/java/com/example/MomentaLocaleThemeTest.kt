package com.example

import com.example.core.common.AppLanguage
import com.example.core.common.AppLanguageMode
import com.example.core.common.formatRelativeMomentTime
import com.example.core.designsystem.DarkMomentaPalette
import com.example.core.designsystem.LightMomentaPalette
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.resolveIsDark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MomentaLocaleThemeTest {

    @Test
    fun `auto language resolves from device locale strictly without GPS`() {
        assertEquals(AppLanguage.AR_EG, AppLanguageMode.AUTO.resolve(Locale.forLanguageTag("ar-EG")))
        assertEquals(AppLanguage.AR, AppLanguageMode.AUTO.resolve(Locale.forLanguageTag("ar-SA")))
        assertEquals(AppLanguage.AR, AppLanguageMode.AUTO.resolve(Locale.forLanguageTag("ar-AE")))
        assertEquals(AppLanguage.AR, AppLanguageMode.AUTO.resolve(Locale.forLanguageTag("ar")))
        assertEquals(AppLanguage.EN, AppLanguageMode.AUTO.resolve(Locale.forLanguageTag("en-US")))
        assertEquals(AppLanguage.EN, AppLanguageMode.AUTO.resolve(Locale.forLanguageTag("fr-FR")))
    }

    @Test
    fun `manual language override ignores device locale and auto reverts cleanly`() {
        val egyptLocale = Locale.forLanguageTag("ar-EG")
        val usLocale = Locale.forLanguageTag("en-US")

        assertEquals(AppLanguage.EN, AppLanguageMode.EN.resolve(egyptLocale))
        assertEquals(AppLanguage.AR, AppLanguageMode.AR.resolve(egyptLocale))
        assertEquals(AppLanguage.AR_EG, AppLanguageMode.AR_EG.resolve(usLocale))
        assertEquals(AppLanguage.AR_EG, AppLanguageMode.AUTO.resolve(egyptLocale))
        assertEquals(AppLanguage.EN, AppLanguageMode.AUTO.resolve(usLocale))
    }

    @Test
    fun `egyptian arabic and standard arabic map safely to firestore and use distinct phrasing`() {
        assertEquals("AR", AppLanguage.AR_EG.firestoreCode)
        assertEquals("AR", AppLanguage.AR.firestoreCode)
        assertEquals("EN", AppLanguage.EN.firestoreCode)
        assertTrue(AppLanguage.AR_EG.isRtl)
        assertTrue(AppLanguage.AR.isRtl)
        assertFalse(AppLanguage.EN.isRtl)

        val now = System.currentTimeMillis()
        assertEquals("دلوقتي", formatRelativeMomentTime(now, isArabic = true, language = AppLanguage.AR_EG))
        assertEquals("الآن", formatRelativeMomentTime(now, isArabic = true, language = AppLanguage.AR))
        assertEquals("Just now", formatRelativeMomentTime(now, isArabic = false, language = AppLanguage.EN))
    }

    @Test
    fun `theme mode resolves light, dark, and system correctly with distinct editorial palettes`() {
        assertTrue(resolveIsDark(ThemeMode.SYSTEM, systemDark = true))
        assertFalse(resolveIsDark(ThemeMode.SYSTEM, systemDark = false))
        assertFalse(resolveIsDark(ThemeMode.LIGHT, systemDark = true))
        assertTrue(resolveIsDark(ThemeMode.DARK, systemDark = false))

        assertTrue(DarkMomentaPalette.isDark)
        assertFalse(LightMomentaPalette.isDark)
        assertNotEquals(DarkMomentaPalette.background, LightMomentaPalette.background)
        assertEquals(0xFF171717L, DarkMomentaPalette.background.value.shr(32).toLong() and 0xFFFFFFFFL)
        assertEquals(0xFFF5F2ECL, LightMomentaPalette.background.value.shr(32).toLong() and 0xFFFFFFFFL)
    }
}
