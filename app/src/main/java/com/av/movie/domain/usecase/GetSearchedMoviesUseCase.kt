package com.av.movie.domain.usecase

import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.SearchedMovieHistoryEntry
import com.av.movie.domain.repository.MovieRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

/**
 * Fetches details for all searched movie entries in parallel, waits for all requests to finish,
 * skips individual failures, and preserves descending selection timestamp order.
 */
class GetSearchedMoviesUseCase @Inject constructor(
    private val movieRepository: MovieRepository
) {
    suspend operator fun invoke(entries: List<SearchedMovieHistoryEntry>): List<Movie> {
        val orderedEntries = entries
            .sortedByDescending { it.selectedAtMillis }
            .distinctBy { it.movieId }
        if (orderedEntries.isEmpty()) return emptyList()

        return coroutineScope {
            orderedEntries.map { entry ->
                async {
                    val result = try {
                        movieRepository.getMovieDetail(entry.movieId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        return@async null
                    }
                    (result as? ResultData.Success)?.data?.toMovie()
                }
            }.awaitAll().filterNotNull()
        }
    }

    private fun MovieDetail.toMovie(): Movie = Movie(
        adult = adult,
        backdropPath = backdropPath,
        genreIds = genres.map { it.id },
        id = id,
        originalLanguage = originalLanguage,
        originalTitle = originalTitle,
        overview = overview,
        popularity = popularity,
        posterPath = posterPath,
        releaseDate = releaseDate,
        title = title,
        video = video,
        voteAverage = voteAverage,
        voteCount = voteCount,
        isFavorite = isFavorite
    )
}
