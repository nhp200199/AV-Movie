package com.av.movie.domain.usecase

import com.av.movie.domain.model.SearchedMovieHistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class ManageSearchedMoviesUseCaseTest {

    private val useCase = ManageSearchedMoviesUseCase()

    @Test
    fun upsertMovie_addsMoviesSortedDescendingBySelectedAtMillis() {
        val first = useCase.upsertMovie(
            current = emptyList(),
            movieId = 101,
            selectedAtMillis = 1_000L
        )
        val second = useCase.upsertMovie(
            current = first,
            movieId = 202,
            selectedAtMillis = 2_000L
        )

        assertEquals(
            listOf(
                SearchedMovieHistoryEntry(movieId = 202, selectedAtMillis = 2_000L),
                SearchedMovieHistoryEntry(movieId = 101, selectedAtMillis = 1_000L)
            ),
            second
        )
    }

    @Test
    fun upsertMovie_deduplicatesMovieIdAndMovesReselectedMovieToTop() {
        val initial = listOf(
            SearchedMovieHistoryEntry(movieId = 303, selectedAtMillis = 3_000L),
            SearchedMovieHistoryEntry(movieId = 202, selectedAtMillis = 2_000L),
            SearchedMovieHistoryEntry(movieId = 101, selectedAtMillis = 1_000L)
        )

        val updated = useCase.upsertMovie(
            current = initial,
            movieId = 101,
            selectedAtMillis = 4_000L
        )

        assertEquals(
            listOf(
                SearchedMovieHistoryEntry(movieId = 101, selectedAtMillis = 4_000L),
                SearchedMovieHistoryEntry(movieId = 303, selectedAtMillis = 3_000L),
                SearchedMovieHistoryEntry(movieId = 202, selectedAtMillis = 2_000L)
            ),
            updated
        )
    }

    @Test
    fun upsertMovie_capsHistoryAtFiveMostRecentMovies() {
        val fiveEntries = listOf(
            SearchedMovieHistoryEntry(movieId = 5, selectedAtMillis = 5_000L),
            SearchedMovieHistoryEntry(movieId = 4, selectedAtMillis = 4_000L),
            SearchedMovieHistoryEntry(movieId = 3, selectedAtMillis = 3_000L),
            SearchedMovieHistoryEntry(movieId = 2, selectedAtMillis = 2_000L),
            SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 1_000L)
        )

        val updated = useCase.upsertMovie(
            current = fiveEntries,
            movieId = 6,
            selectedAtMillis = 6_000L
        )

        assertEquals(ManageSearchedMoviesUseCase.MAX_SEARCHED_MOVIES, updated.size)
        assertEquals(listOf(6, 5, 4, 3, 2), updated.map { it.movieId })
    }

    @Test
    fun normalize_deduplicatesKeepsLatestTimestampSortsDescendingAndCapsAtFive() {
        val raw = listOf(
            SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 100L),
            SearchedMovieHistoryEntry(movieId = 2, selectedAtMillis = 200L),
            SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 900L),
            SearchedMovieHistoryEntry(movieId = 3, selectedAtMillis = 300L),
            SearchedMovieHistoryEntry(movieId = 4, selectedAtMillis = 400L),
            SearchedMovieHistoryEntry(movieId = 5, selectedAtMillis = 500L),
            SearchedMovieHistoryEntry(movieId = 6, selectedAtMillis = 600L)
        )

        val normalized = useCase.normalize(raw)

        assertEquals(
            listOf(
                SearchedMovieHistoryEntry(movieId = 1, selectedAtMillis = 900L),
                SearchedMovieHistoryEntry(movieId = 6, selectedAtMillis = 600L),
                SearchedMovieHistoryEntry(movieId = 5, selectedAtMillis = 500L),
                SearchedMovieHistoryEntry(movieId = 4, selectedAtMillis = 400L),
                SearchedMovieHistoryEntry(movieId = 3, selectedAtMillis = 300L)
            ),
            normalized
        )
    }
}
