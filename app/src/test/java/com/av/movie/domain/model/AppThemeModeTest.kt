package com.av.movie.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeModeTest {

    @Test
    fun defaultThemeMode_isLight() {
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.DEFAULT)
        assertEquals("light", AppThemeMode.LIGHT.code)
        assertEquals("dark", AppThemeMode.DARK.code)
        assertEquals("system", AppThemeMode.SYSTEM.code)
    }

    @Test
    fun fromCode_resolvesKnownCodesCaseInsensitivelyAndTrimmed() {
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromCode("light"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromCode(" LIGHT "))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromCode("dark"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromCode(" Dark "))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromCode("system"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromCode(" System "))
    }

    @Test
    fun fromCode_fallsBackToDefaultForNullBlankOrUnknown() {
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromCode(null))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromCode(""))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromCode("   "))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromCode("amoled"))
    }

    @Test
    fun resolveIsDarkTheme_respectsModeAndSystemSetting() {
        assertFalse(AppThemeMode.LIGHT.resolveIsDarkTheme(isSystemInDarkTheme = false))
        assertFalse(AppThemeMode.LIGHT.resolveIsDarkTheme(isSystemInDarkTheme = true))

        assertTrue(AppThemeMode.DARK.resolveIsDarkTheme(isSystemInDarkTheme = false))
        assertTrue(AppThemeMode.DARK.resolveIsDarkTheme(isSystemInDarkTheme = true))

        assertFalse(AppThemeMode.SYSTEM.resolveIsDarkTheme(isSystemInDarkTheme = false))
        assertTrue(AppThemeMode.SYSTEM.resolveIsDarkTheme(isSystemInDarkTheme = true))
    }
}