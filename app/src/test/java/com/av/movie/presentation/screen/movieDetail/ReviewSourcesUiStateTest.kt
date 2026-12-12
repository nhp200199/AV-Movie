package com.av.movie.presentation.screen.movieDetail

import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.model.prioritizePlayable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewSourcesUiStateTest {

    private val sampleSources = listOf(
        ReviewSource(
            id = "review_1",
            title = "Review 1",
            channelName = "Channel 1",
            youtubeUrl = "https://www.youtube.com/watch?v=_ZBYN01c7OM",
            videoId = "_ZBYN01c7OM"
        ),
        ReviewSource(
            id = "review_2",
            title = "Review 2",
            channelName = "Channel 2",
            youtubeUrl = "https://www.youtube.com/watch?v=uwd0uX0h1Mc",
            videoId = "uwd0uX0h1Mc"
        )
    )

    @Test
    fun selectedSource_autoSelectsFirstItemWhenSelectedSourceIdIsNullOrMissing() {
        val initialState = ReviewSourcesUiState(sources = sampleSources)
        assertEquals(sampleSources.first(), initialState.selectedSource)

        val missingSelectionState = ReviewSourcesUiState(
            sources = sampleSources,
            selectedSourceId = "non_existent"
        )
        assertEquals(sampleSources.first(), missingSelectionState.selectedSource)
    }

    @Test
    fun selectedSource_returnsMatchingSourceWhenSelectedSourceIdIsValid() {
        val state = ReviewSourcesUiState(
            sources = sampleSources,
            selectedSourceId = "review_2"
        )
        assertEquals(sampleSources[1], state.selectedSource)
    }

    @Test
    fun selectedSource_returnsNullWhenSourcesIsEmpty() {
        val emptyState = ReviewSourcesUiState(
            sources = emptyList(),
            selectedSourceId = "review_1"
        )
        assertNull(emptyState.selectedSource)
    }

    @Test
    fun resolveReviewSourcesState_selectsFirstByDefaultAndPreservesSelectionOnRefresh() {
        val firstLoad = resolveReviewSourcesOnSuccess(
            sources = sampleSources,
            previousSelectedId = null,
            preserveExistingSelection = false
        )
        assertFalse(firstLoad.isLoading)
        assertEquals("review_1", firstLoad.selectedSourceId)
        assertEquals(sampleSources.first(), firstLoad.selectedSource)
        assertNull(firstLoad.errorMessage)

        val refreshWithExisting = resolveReviewSourcesOnSuccess(
            sources = sampleSources,
            previousSelectedId = "review_2",
            preserveExistingSelection = true
        )
        assertEquals("review_2", refreshWithExisting.selectedSourceId)
        assertEquals(sampleSources[1], refreshWithExisting.selectedSource)

        val switchMovieResetsSelection = resolveReviewSourcesOnSuccess(
            sources = sampleSources,
            previousSelectedId = "review_2",
            preserveExistingSelection = false
        )
        assertEquals("review_1", switchMovieResetsSelection.selectedSourceId)
        assertEquals(sampleSources.first(), switchMovieResetsSelection.selectedSource)
    }

    @Test
    fun selectSource_updatesSelectionOnlyForKnownId() {
        val initial = ReviewSourcesUiState(
            sources = sampleSources,
            selectedSourceId = "review_1"
        )
        val updated = initial.withSelectedSource("review_2")
        assertEquals("review_2", updated.selectedSourceId)
        assertEquals(sampleSources[1], updated.selectedSource)

        val ignoredUnknown = updated.withSelectedSource("unknown_id")
        assertEquals("review_2", ignoredUnknown.selectedSourceId)
    }

    @Test
    fun hasMatchingWatchProgress_returnsTrueOnlyWhenEmbeddableReviewMatchesSavedProgress() {
        val savedProgress = WatchProgress(
            movieId = 550,
            videoId = "_ZBYN01c7OM",
            movieTitle = "Gladiator II",
            backdropPath = "/backdrop.jpg",
            positionSeconds = 85f,
            durationSeconds = 300f,
            lastWatchedAtMillis = 1_000L
        )

        assertTrue(hasMatchingWatchProgress(sampleSources[0], savedProgress))
        assertFalse(hasMatchingWatchProgress(sampleSources[1], savedProgress))
        assertFalse(hasMatchingWatchProgress(sampleSources[0], null))
        assertFalse(
            hasMatchingWatchProgress(
                sampleSources[0],
                savedProgress.copy(positionSeconds = 0f)
            )
        )
        assertFalse(
            hasMatchingWatchProgress(
                sampleSources[0].copy(isEmbeddable = false),
                savedProgress
            )
        )
        assertFalse(hasMatchingWatchProgress(null, savedProgress))
    }

    @Test
    fun prioritizePlayable_placesEmbeddableFirstAndKeepsRelativeOrderWhenNonePlayable() {
        val mixed = listOf(
            sampleSources[0].copy(id = "r1", isEmbeddable = false),
            sampleSources[1].copy(id = "r2", isEmbeddable = true),
            sampleSources[0].copy(id = "r3", isEmbeddable = false),
            sampleSources[1].copy(id = "r4", isEmbeddable = true)
        )
        assertEquals(listOf("r2", "r4", "r1", "r3"), mixed.prioritizePlayable().map { it.id })

        val resolvedMixed = resolveReviewSourcesOnSuccess(
            sources = mixed,
            previousSelectedId = null,
            preserveExistingSelection = false
        )
        assertEquals(listOf("r2", "r4", "r1", "r3"), resolvedMixed.sources.map { it.id })
        assertEquals("r2", resolvedMixed.selectedSourceId)

        val nonePlayable = listOf(
            sampleSources[0].copy(id = "be_rank_1", isEmbeddable = false),
            sampleSources[1].copy(id = "be_rank_2", isEmbeddable = false)
        )
        val resolvedNone = resolveReviewSourcesOnSuccess(
            sources = nonePlayable,
            previousSelectedId = null,
            preserveExistingSelection = false
        )
        assertEquals(listOf("be_rank_1", "be_rank_2"), resolvedNone.sources.map { it.id })
        assertEquals("be_rank_1", resolvedNone.selectedSourceId)

        val resolvedWithProgress = resolveReviewSourcesOnSuccess(
            sources = mixed,
            previousSelectedId = null,
            preserveExistingSelection = false,
            preferredVideoId = sampleSources[1].videoId
        )
        assertEquals("r2", resolvedWithProgress.selectedSourceId)
    }
}