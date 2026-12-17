package com.av.movie.presentation.screen.movieDetail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieDetailHeroHelpersTest {

    @Test
    fun resolveHeroDisplayMode_returnsPlaceholderNoScrim_whenPosterNotLoadedAndNoYouTube() {
        assertEquals(
            HeroDisplayMode.PLACEHOLDER_NO_SCRIM,
            resolveHeroDisplayMode(
                hasSelectedReview = false,
                isYouTubeThumbnailReady = false,
                isPosterLoaded = false
            )
        )
        assertEquals(
            HeroDisplayMode.PLACEHOLDER_NO_SCRIM,
            resolveHeroDisplayMode(
                hasSelectedReview = true,
                isYouTubeThumbnailReady = false,
                isPosterLoaded = false
            )
        )
    }

    @Test
    fun resolveHeroDisplayMode_returnsPosterWithScrim_whileWaitingForYouTubeOrWithoutVideo() {
        assertEquals(
            HeroDisplayMode.POSTER_WITH_SCRIM,
            resolveHeroDisplayMode(
                hasSelectedReview = false,
                isYouTubeThumbnailReady = false,
                isPosterLoaded = true
            )
        )
        assertEquals(
            HeroDisplayMode.POSTER_WITH_SCRIM,
            resolveHeroDisplayMode(
                hasSelectedReview = true,
                isYouTubeThumbnailReady = false,
                isPosterLoaded = true
            )
        )
    }

    @Test
    fun resolveHeroDisplayMode_returnsYouTubeWithBlur_whenReviewExistsAndThumbnailReady() {
        assertEquals(
            HeroDisplayMode.YOUTUBE_THUMBNAIL_WITH_BLUR,
            resolveHeroDisplayMode(
                hasSelectedReview = true,
                isYouTubeThumbnailReady = true,
                isPosterLoaded = false
            )
        )
        assertEquals(
            HeroDisplayMode.YOUTUBE_THUMBNAIL_WITH_BLUR,
            resolveHeroDisplayMode(
                hasSelectedReview = true,
                isYouTubeThumbnailReady = true,
                isPosterLoaded = true
            )
        )
        assertEquals(
            HeroDisplayMode.POSTER_WITH_SCRIM,
            resolveHeroDisplayMode(
                hasSelectedReview = false,
                isYouTubeThumbnailReady = true,
                isPosterLoaded = true
            )
        )
    }

    @Test
    fun detectLetterboxInsets_trimsHorizontalBlackBars_from4By3Image() {
        val width = 40
        val height = 30
        val black = 0xFF000000.toInt()
        val blue = 0xFF2266CC.toInt()
        val pixels = IntArray(width * height) { index ->
            val y = index / width
            if (y < 4 || y >= height - 4) black else blue
        }

        val insets = detectLetterboxInsets(pixels, width, height)

        assertEquals(0, insets.left)
        assertEquals(4, insets.top)
        assertEquals(0, insets.right)
        assertEquals(4, insets.bottom)
    }

    @Test
    fun detectLetterboxInsets_trimsVerticalBlackBars_fromShortsThumbnail() {
        val width = 40
        val height = 30
        val black = 0xFF020202.toInt()
        val coral = 0xFFE55544.toInt()
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            if (x < 8 || x >= width - 8) black else coral
        }

        val insets = detectLetterboxInsets(pixels, width, height)

        assertEquals(8, insets.left)
        assertEquals(0, insets.top)
        assertEquals(8, insets.right)
        assertEquals(0, insets.bottom)
    }

    @Test
    fun detectLetterboxInsets_doesNotOverTrim_allDarkScene() {
        val width = 20
        val height = 20
        val nearBlack = 0xFF050505.toInt()
        val pixels = IntArray(width * height) { nearBlack }

        val insets = detectLetterboxInsets(pixels, width, height)

        assertEquals(LetterboxInsets(0, 0, 0, 0), insets)
    }

    @Test
    fun extractHeroEdgeColors_picksDominantColorsPerVerticalBand() {
        val width = 12
        val height = 12
        val red = 0xFFD9381E.toInt()
        val green = 0xFF28A745.toInt()
        val blue = 0xFF1E88E5.toInt()
        val pixels = IntArray(width * height) { index ->
            val y = index / width
            when {
                y < 4 -> red
                y < 8 -> green
                else -> blue
            }
        }

        val colors = extractHeroEdgeColors(pixels, width, height)

        assertEquals(red, colors.topArgb)
        assertEquals(green, colors.middleArgb)
        assertEquals(blue, colors.bottomArgb)
    }

    @Test
    fun blurArgbPixels_softensSharpStepEdgeAcrossNeighbors() {
        val width = 10
        val height = 10
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            if (x < 5) black else white
        }

        val blurred = blurArgbPixels(pixels, width, height, radius = 2)
        val centerLeftRed = (blurred[5 * width + 4] ushr 16) and 0xFF
        val centerRightRed = (blurred[5 * width + 5] ushr 16) and 0xFF

        assertEquals(pixels.size, blurred.size)
        assertTrue(centerLeftRed in 1..254)
        assertTrue(centerRightRed in 1..254)
        assertNotEquals(0, centerLeftRed)
        assertNotEquals(255, centerRightRed)
    }
}