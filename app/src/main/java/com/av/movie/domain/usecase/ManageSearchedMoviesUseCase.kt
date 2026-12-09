package com.av.movie.domain.usecase

import com.av.movie.domain.model.SearchedMovieHistoryEntry
import javax.inject.Inject

/**
 * Enforces the searched movie history policy: deduplicated by movieId with
 * newest selection timestamp kept, sorted descending by selection time, and capped at 5 items.
 */
class ManageSearchedMoviesUseCase @Inject constructor() {

    fun upsertMovie(
        current: List<SearchedMovieHistoryEntry>,
        movieId: Int,
        selectedAtMillis: Long,
        maxSize: Int = MAX_SEARCHED_MOVIES
    ): List<SearchedMovieHistoryEntry> {
        val updated = current.filterNot { it.movieId == movieId } +
            SearchedMovieHistoryEntry(
                movieId = movieId,
                selectedAtMillis = selectedAtMillis
            )
        return normalize(updated, maxSize)
    }

    fun normalize(
        entries: List<SearchedMovieHistoryEntry>,
        maxSize: Int = MAX_SEARCHED_MOVIES
    ): List<SearchedMovieHistoryEntry> {
        if (maxSize <= 0) return emptyList()
        val deduplicated = LinkedHashMap<Int, SearchedMovieHistoryEntry>()
        for (entry in entries) {
            val existing = deduplicated[entry.movieId]
            if (existing == null || entry.selectedAtMillis > existing.selectedAtMillis) {
                deduplicated[entry.movieId] = entry
            }
        }
        return deduplicated.values
            .sortedByDescending { it.selectedAtMillis }
            .take(maxSize)
    }

    companion object {
        const val MAX_SEARCHED_MOVIES = 5
    }
}
