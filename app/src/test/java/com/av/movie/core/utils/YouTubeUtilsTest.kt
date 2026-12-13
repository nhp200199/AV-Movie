package com.av.movie.core.utils

import com.av.movie.domain.model.ReviewSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeUtilsTest {

    @Test
    fun extractYouTubeVideoId_parsesAllSupportedFormats() {
        assertEquals(
            "dQw4w9WgXcQ",
            extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            extractYouTubeVideoId("https://m.youtube.com/watch?feature=share&v=dQw4w9WgXcQ&t=42s")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            extractYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?t=15")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            extractYouTubeVideoId("https://www.youtube.com/embed/dQw4w9WgXcQ?autoplay=1")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            extractYouTubeVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ")
        )
        assertEquals(
            "_ZBYN01c7OM",
            extractYouTubeVideoId("  _ZBYN01c7OM  ")
        )
    }

    @Test
    fun extractYouTubeVideoId_returnsNullForInvalidOrNonYouTubeInputs() {
        assertNull(extractYouTubeVideoId(""))
        assertNull(extractYouTubeVideoId("   "))
        assertNull(extractYouTubeVideoId("https://vimeo.com/123456789"))
        assertNull(extractYouTubeVideoId("https://notyoutube.com/watch?v=dQw4w9WgXcQ"))
        assertNull(extractYouTubeVideoId("https://www.youtube.com/watch"))
        assertNull(extractYouTubeVideoId("too-short"))
    }

    @Test
    fun getYouTubeThumbnailUrl_returnsHqDefaultOrEmptyWhenBlank() {
        assertEquals(
            "https://img.youtube.com/vi/_ZBYN01c7OM/hqdefault.jpg",
            getYouTubeThumbnailUrl("_ZBYN01c7OM")
        )
        assertEquals(
            "https://img.youtube.com/vi/_ZBYN01c7OM/hqdefault.jpg",
            getYouTubeThumbnailUrl("  _ZBYN01c7OM  ")
        )
        assertEquals("", getYouTubeThumbnailUrl(""))
        assertEquals("", getYouTubeThumbnailUrl("   "))
    }

    @Test
    fun resolveMovieHeroImageUrl_prefersSelectedReviewThumbnailAndFallsBackToPosterOrBackdrop() {
        val reviewSource = ReviewSource(
            id = "r1",
            title = "Review",
            channelName = "Channel",
            youtubeUrl = "https://www.youtube.com/watch?v=_ZBYN01c7OM",
            videoId = "_ZBYN01c7OM"
        )

        assertEquals(
            "https://img.youtube.com/vi/_ZBYN01c7OM/hqdefault.jpg",
            resolveMovieHeroImageUrl(
                selectedReview = reviewSource,
                posterPath = "/poster.jpg",
                backdropPath = "/backdrop.jpg"
            )
        )

        val apiThumbnailSource = reviewSource.copy(
            thumbnailUrl = "https://i.ytimg.com/vi/_ZBYN01c7OM/hqdefault.jpg"
        )
        assertEquals(
            "https://i.ytimg.com/vi/_ZBYN01c7OM/hqdefault.jpg",
            resolveMovieHeroImageUrl(
                selectedReview = apiThumbnailSource,
                posterPath = "/poster.jpg",
                backdropPath = "/backdrop.jpg"
            )
        )

        val urlOnlySource = reviewSource.copy(videoId = "")
        assertEquals(
            "https://img.youtube.com/vi/_ZBYN01c7OM/hqdefault.jpg",
            resolveMovieHeroImageUrl(
                selectedReview = urlOnlySource,
                posterPath = "/poster.jpg",
                backdropPath = "/backdrop.jpg"
            )
        )

        assertEquals(
            getFullPosterPath("/poster.jpg"),
            resolveMovieHeroImageUrl(
                selectedReview = null,
                posterPath = "/poster.jpg",
                backdropPath = "/backdrop.jpg"
            )
        )

        assertEquals(
            getFullPosterPath("/backdrop.jpg"),
            resolveMovieHeroImageUrl(
                selectedReview = null,
                posterPath = "",
                backdropPath = "/backdrop.jpg"
            )
        )

        assertEquals(
            "",
            resolveMovieHeroImageUrl(
                selectedReview = null,
                posterPath = "",
                backdropPath = ""
            )
        )
    }

    @Test
    fun isPlayableYouTubeVideo_checksSiteAndKey() {
        assertTrue(isPlayableYouTubeVideo(site = "YouTube", key = "_ZBYN01c7OM"))
        assertTrue(isPlayableYouTubeVideo(site = "youtube", key = "_ZBYN01c7OM"))
        assertFalse(isPlayableYouTubeVideo(site = "Vimeo", key = "123456"))
        assertFalse(isPlayableYouTubeVideo(site = "YouTube", key = ""))
        assertFalse(isPlayableYouTubeVideo(site = "YouTube", key = "   "))
    }

    @Test
    fun buildYouTubeWatchUrl_prefersExplicitUrlAndFallsBackToVideoId() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            buildYouTubeWatchUrl(
                videoId = "dQw4w9WgXcQ",
                youtubeUrl = "  https://www.youtube.com/watch?v=dQw4w9WgXcQ  "
            )
        )
        assertEquals(
            "https://www.youtube.com/watch?v=_ZBYN01c7OM",
            buildYouTubeWatchUrl(videoId = " _ZBYN01c7OM ", youtubeUrl = "")
        )
        assertEquals("", buildYouTubeWatchUrl(videoId = "", youtubeUrl = "   "))
    }

    @Test
    fun buildYouTubeWatchUrl_rejectsNonHttpsOrUntrustedHostsAndFallsBackToVideoId() {
        assertEquals(
            "https://www.youtube.com/watch?v=_ZBYN01c7OM",
            buildYouTubeWatchUrl(
                videoId = "_ZBYN01c7OM",
                youtubeUrl = "http://www.youtube.com/watch?v=_ZBYN01c7OM"
            )
        )
        assertEquals(
            "https://www.youtube.com/watch?v=_ZBYN01c7OM",
            buildYouTubeWatchUrl(
                videoId = "_ZBYN01c7OM",
                youtubeUrl = "https://evil.example.com/watch?v=_ZBYN01c7OM"
            )
        )
        assertEquals(
            "https://www.youtube.com/watch?v=_ZBYN01c7OM",
            buildYouTubeWatchUrl(
                videoId = "_ZBYN01c7OM",
                youtubeUrl = "intent://scan/#Intent;scheme=https;end"
            )
        )
        assertEquals(
            "https://www.youtube.com/watch?v=_ZBYN01c7OM",
            buildYouTubeWatchUrl(
                videoId = "_ZBYN01c7OM",
                youtubeUrl = "https://youtube.com@evil.example.com/watch?v=_ZBYN01c7OM"
            )
        )
        assertEquals(
            "https://youtu.be/_ZBYN01c7OM",
            buildYouTubeWatchUrl(
                videoId = "",
                youtubeUrl = "https://youtu.be/_ZBYN01c7OM"
            )
        )
        assertEquals("", buildYouTubeWatchUrl(videoId = "", youtubeUrl = "javascript:alert(1)"))
        assertEquals("", buildYouTubeWatchUrl(videoId = "bad&param=1", youtubeUrl = ""))
    }
}