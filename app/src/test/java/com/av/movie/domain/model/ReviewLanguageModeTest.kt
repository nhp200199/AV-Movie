package com.av.movie.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewLanguageModeTest {

    @Test
    fun defaultMode_isAppLanguage() {
        assertEquals(ReviewLanguageMode.APP_LANGUAGE, ReviewLanguageMode.DEFAULT)
        assertEquals("app_language", ReviewLanguageMode.APP_LANGUAGE.code)
        assertEquals("all_languages", ReviewLanguageMode.ALL_LANGUAGES.code)
    }

    @Test
    fun fromCode_resolvesKnownCodesCaseInsensitivelyAndTrimmed() {
        assertEquals(ReviewLanguageMode.APP_LANGUAGE, ReviewLanguageMode.fromCode("app_language"))
        assertEquals(ReviewLanguageMode.APP_LANGUAGE, ReviewLanguageMode.fromCode(" APP_LANGUAGE "))
        assertEquals(ReviewLanguageMode.ALL_LANGUAGES, ReviewLanguageMode.fromCode("all_languages"))
        assertEquals(ReviewLanguageMode.ALL_LANGUAGES, ReviewLanguageMode.fromCode(" All_Languages "))
    }

    @Test
    fun fromCode_fallsBackToDefaultForNullBlankOrUnknown() {
        assertEquals(ReviewLanguageMode.APP_LANGUAGE, ReviewLanguageMode.fromCode(null))
        assertEquals(ReviewLanguageMode.APP_LANGUAGE, ReviewLanguageMode.fromCode(""))
        assertEquals(ReviewLanguageMode.APP_LANGUAGE, ReviewLanguageMode.fromCode("   "))
        assertEquals(ReviewLanguageMode.APP_LANGUAGE, ReviewLanguageMode.fromCode("other"))
    }
}