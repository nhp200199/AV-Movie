package com.av.movie.core.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageUtilsTest {

    @Test
    fun getFullPosterPath_normalizesSlashesAndUsesUnifiedHost() {
        assertEquals(
            "https://image.tmdb.org/t/p/w440_and_h660_face/abc.jpg",
            getFullPosterPath("/abc.jpg")
        )
        assertEquals(
            "https://image.tmdb.org/t/p/w440_and_h660_face/abc.jpg",
            getFullPosterPath("abc.jpg")
        )
        assertEquals("", getFullPosterPath("   "))
    }

    @Test
    fun getFullBackdropPath_usesUnifiedHostAndPreservesFullUrl() {
        assertEquals(
            "https://image.tmdb.org/t/p/w250_and_h141_face/backdrop.jpg",
            getFullBackdropPath("/backdrop.jpg")
        )
        val fullUrl = "https://image.tmdb.org/t/p/w250_and_h141_face/already_full.jpg"
        assertEquals(fullUrl, getFullPosterPath(fullUrl))
        assertEquals(fullUrl, getFullBackdropPath(fullUrl))
    }

    @Test
    fun getCastProfilePath_avoidsDoubleSlashAndHandlesNullOrBlank() {
        assertEquals(
            "https://image.tmdb.org/t/p/w138_and_h175_face/actor.jpg",
            getCastProfilePath("/actor.jpg")
        )
        assertEquals(
            "https://image.tmdb.org/t/p/w138_and_h175_face/actor.jpg",
            getCastProfilePath("actor.jpg")
        )
        assertEquals("", getCastProfilePath(null))
        assertEquals("", getCastProfilePath(""))
    }
}