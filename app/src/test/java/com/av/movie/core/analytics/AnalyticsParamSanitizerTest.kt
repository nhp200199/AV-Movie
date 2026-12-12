package com.av.movie.core.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AnalyticsParamSanitizerTest {

    @Test
    fun sanitizeName_normalizesAndTruncatesTo40Chars() {
        assertEquals("movie_card_click", AnalyticsParamSanitizer.sanitizeName("movie_card_click"))
        assertEquals("movie_card_click", AnalyticsParamSanitizer.sanitizeName(" Movie Card-Click "))

        val longName = "a".repeat(60)
        val sanitized = AnalyticsParamSanitizer.sanitizeName(longName)
        assertEquals(40, sanitized.length)
    }

    @Test
    fun sanitizeParams_convertsBooleansTruncatesStringsAndDropsBlankKeys() {
        val longString = "x".repeat(150)
        val raw = mapOf<String, Any>(
            "is_completed" to true,
            "is_resume" to false,
            "movie_id" to 550,
            "watched_seconds" to 42L,
            "query" to longString,
            "   " to "ignored",
            "key_exceeding_forty_characters_1234567890_extra" to "ok"
        )

        val sanitized = AnalyticsParamSanitizer.sanitizeParams(raw)

        assertEquals("true", sanitized["is_completed"])
        assertEquals("false", sanitized["is_resume"])
        assertEquals(550L, sanitized["movie_id"])
        assertEquals(42L, sanitized["watched_seconds"])
        assertEquals(100, (sanitized["query"] as String).length)
        assertFalse(sanitized.containsKey("   "))
        assertFalse(sanitized.containsKey(""))
        assertEquals("ok", sanitized["key_exceeding_forty_characters_123456789"])
    }
}