package com.av.movie.presentation.screen.search

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.av.avmovie.R
import com.av.movie.core.network.DataErrorType
import com.av.movie.domain.model.AvailableSearchFilters
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.SearchMovieFilter
import com.av.movie.domain.model.SearchSortOption
import java.util.Locale

sealed class SearchResultState {
    data object Idle : SearchResultState()
    data object Loading : SearchResultState()
    data class Success(val movies: List<Movie>) : SearchResultState()
    data class Error(
        val errorType: DataErrorType = DataErrorType.API,
        val errorCode: String? = null
    ) : SearchResultState()
}

sealed class ActiveFilterChip {
    abstract val stableKey: String

    data class GenreChip(
        val genreId: Int,
        val genreName: String?
    ) : ActiveFilterChip() {
        override val stableKey: String = "genre_$genreId"
    }

    data class LanguageChip(
        val languageCode: String,
        val displayName: String
    ) : ActiveFilterChip() {
        override val stableKey: String = "lang_${languageCode.lowercase(Locale.ENGLISH)}"
    }

    data class YearChip(val year: Int) : ActiveFilterChip() {
        override val stableKey: String = "year_$year"
    }

    data class MinRatingChip(
        val minRating: Double,
        val formattedRating: String
    ) : ActiveFilterChip() {
        override val stableKey: String = "rating_$minRating"
    }

    data class SortChip(val sortOption: SearchSortOption) : ActiveFilterChip() {
        override val stableKey: String = "sort_${sortOption.name}"
    }
}

@StringRes
internal fun SearchSortOption.labelRes(): Int = when (this) {
    SearchSortOption.POPULARITY -> R.string.search_sort_popularity
    SearchSortOption.LATEST_RELEASE -> R.string.search_sort_latest_release
    SearchSortOption.TOP_RATED -> R.string.search_sort_top_rated
    SearchSortOption.MOST_VOTED -> R.string.search_sort_most_voted
}

@Composable
internal fun ActiveFilterChip.resolveLabel(): String = when (this) {
    is ActiveFilterChip.GenreChip -> genreName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.search_filter_genre_fallback, genreId)

    is ActiveFilterChip.LanguageChip -> displayName
    is ActiveFilterChip.YearChip -> year.toString()
    is ActiveFilterChip.MinRatingChip -> formattedRating
    is ActiveFilterChip.SortChip -> stringResource(
        R.string.search_chip_sort_format,
        stringResource(sortOption.labelRes())
    )
}

internal fun shouldShowFilterIcon(
    rawMovieCount: Int,
    displayedMovieCount: Int,
    hasActiveFilter: Boolean
): Boolean = displayedMovieCount > 2 || (hasActiveFilter && rawMovieCount > 2)

internal fun formatRatingThresholdLabel(threshold: Double): String =
    String.format(Locale.US, "%.1f+ ★", threshold)

internal fun buildActiveFilterChips(
    filter: SearchMovieFilter,
    availableFilters: AvailableSearchFilters
): List<ActiveFilterChip> {
    if (filter.isEmpty) return emptyList()

    val chips = mutableListOf<ActiveFilterChip>()
    val genreNameById = availableFilters.genres.associate { it.id to it.name }
    filter.genreIds.forEach { genreId ->
        chips.add(
            ActiveFilterChip.GenreChip(
                genreId = genreId,
                genreName = genreNameById[genreId]?.takeIf { it.isNotBlank() }
            )
        )
    }

    filter.originalLanguage?.let { code ->
        val display = availableFilters.languages
            .firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?.displayName
            ?: code.uppercase(Locale.ENGLISH)
        chips.add(ActiveFilterChip.LanguageChip(languageCode = code, displayName = display))
    }

    filter.releaseYear?.let { year ->
        chips.add(ActiveFilterChip.YearChip(year = year))
    }

    filter.minVoteAverage?.let { threshold ->
        chips.add(
            ActiveFilterChip.MinRatingChip(
                minRating = threshold,
                formattedRating = formatRatingThresholdLabel(threshold)
            )
        )
    }

    filter.sortBy?.let { sortOption ->
        chips.add(ActiveFilterChip.SortChip(sortOption = sortOption))
    }

    return chips
}

internal fun removeFilterChip(
    filter: SearchMovieFilter,
    chip: ActiveFilterChip
): SearchMovieFilter {
    return when (chip) {
        is ActiveFilterChip.GenreChip -> filter.copy(genreIds = filter.genreIds - chip.genreId)
        is ActiveFilterChip.LanguageChip -> filter.copy(originalLanguage = null)
        is ActiveFilterChip.YearChip -> filter.copy(releaseYear = null)
        is ActiveFilterChip.MinRatingChip -> filter.copy(minVoteAverage = null)
        is ActiveFilterChip.SortChip -> filter.copy(sortBy = null)
    }
}