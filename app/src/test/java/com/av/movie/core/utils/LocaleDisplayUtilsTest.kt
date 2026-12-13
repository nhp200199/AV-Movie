package com.av.movie.core.utils

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class LocaleDisplayUtilsTest {

    @Test
    fun resolveLanguageDisplayName_formatsReadableNamesForVietnameseAndEnglishLocales() {
        val viLocale = Locale.forLanguageTag("vi")
        val enLocale = Locale.ENGLISH

        assertEquals("Tiếng Anh", resolveLanguageDisplayName("en", viLocale))
        assertEquals("Tiếng Việt", resolveLanguageDisplayName("vi", viLocale))
        assertEquals("English", resolveLanguageDisplayName("en", enLocale))
        assertEquals("Vietnamese", resolveLanguageDisplayName("vi", enLocale))
        assertEquals("--", resolveLanguageDisplayName("   ", viLocale))
        assertEquals("ZZ", resolveLanguageDisplayName("zz", viLocale))
    }

    @Test
    fun resolveCountryDisplayName_localizesCountryCodeToCurrentAppLocale() {
        val viLocale = Locale.forLanguageTag("vi")
        val enLocale = Locale.ENGLISH

        assertEquals(
            "Hoa Kỳ",
            resolveCountryDisplayName(
                countryCode = "US",
                fallbackCountry = "United States of America",
                displayLocale = viLocale
            )
        )
        assertEquals(
            "United States",
            resolveCountryDisplayName(
                countryCode = "US",
                fallbackCountry = "United States of America",
                displayLocale = enLocale
            )
        )
        assertEquals(
            "Hàn Quốc",
            resolveCountryDisplayName(
                countryCode = "",
                fallbackCountry = "KR",
                displayLocale = viLocale
            )
        )
        assertEquals(
            "--",
            resolveCountryDisplayName(
                countryCode = "",
                fallbackCountry = "",
                displayLocale = viLocale
            )
        )
    }
}