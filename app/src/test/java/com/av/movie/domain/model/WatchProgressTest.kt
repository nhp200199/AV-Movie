package com.av.movie.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WatchProgressTest {

    @Test
    fun progressFraction_returnsZeroWhenDurationIsZeroOrNegative() {
        val zeroDuration = createProgress(positionSeconds = 30f, durationSeconds = 0f)
        val negativeDuration = createProgress(positionSeconds = 30f, durationSeconds = -10f)

        assertEquals(0f, zeroDuration.progressFraction, 0.0001f)
        assertEquals(0f, negativeDuration.progressFraction, 0.0001f)
    }

    @Test
    fun progressFraction_clampsNegativePositionToZero() {
        val negativePosition = createProgress(positionSeconds = -5f, durationSeconds = 120f)

        assertEquals(0f, negativePosition.progressFraction, 0.0001f)
    }

    @Test
    fun progressFraction_clampsPositionExceedingDurationToOne() {
        val overDuration = createProgress(positionSeconds = 150f, durationSeconds = 120f)

        assertEquals(1f, overDuration.progressFraction, 0.0001f)
    }

    @Test
    fun progressFraction_returnsExpectedRatioForValidValues() {
        val halfway = createProgress(positionSeconds = 90f, durationSeconds = 180f)

        assertEquals(0.5f, halfway.progressFraction, 0.0001f)
    }

    @Test
    fun titleFor_returnsEnglishOrVietnameseTitleWithFallback() {
        val bilingual = createProgress(positionSeconds = 30f, durationSeconds = 120f).copy(
            movieTitle = "Sàn Đấu Sinh Tử",
            movieTitleEn = "Fight Club"
        )
        assertEquals("Fight Club", bilingual.titleFor(AppLanguage.ENGLISH))
        assertEquals("Sàn Đấu Sinh Tử", bilingual.titleFor(AppLanguage.VIETNAMESE))

        val viOnly = bilingual.copy(movieTitleEn = "")
        assertEquals("Sàn Đấu Sinh Tử", viOnly.titleFor(AppLanguage.ENGLISH))
        assertEquals("Sàn Đấu Sinh Tử", viOnly.titleFor(AppLanguage.VIETNAMESE))

        val enOnly = bilingual.copy(movieTitle = "")
        assertEquals("Fight Club", enOnly.titleFor(AppLanguage.ENGLISH))
        assertEquals("Fight Club", enOnly.titleFor(AppLanguage.VIETNAMESE))
    }

    private fun createProgress(
        positionSeconds: Float,
        durationSeconds: Float
    ) = WatchProgress(
        movieId = 550,
        videoId = "abc123",
        movieTitle = "Fight Club",
        backdropPath = "/backdrop.jpg",
        positionSeconds = positionSeconds,
        durationSeconds = durationSeconds,
        lastWatchedAtMillis = 1_000L
    )
}
