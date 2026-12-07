package com.av.movie.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {

    @Test
    fun defaultLanguage_isVietnamese() {
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.DEFAULT)
        assertEquals("vi", AppLanguage.VIETNAMESE.code)
        assertEquals("en", AppLanguage.ENGLISH.code)
    }

    @Test
    fun fromCode_resolvesKnownCodesCaseInsensitivelyAndTrimmed() {
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode("vi"))
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode(" VI "))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(" En "))
    }

    @Test
    fun fromCode_fallsBackToDefaultForNullBlankOrUnknown() {
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode(""))
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode("   "))
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode("fr"))
    }
}
