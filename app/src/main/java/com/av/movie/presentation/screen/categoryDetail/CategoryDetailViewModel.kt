package com.av.movie.presentation.screen.categoryDetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import com.av.movie.data.paging.MoviePagingSource
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.MovieListingSource
import com.av.movie.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject

private const val CATEGORY_PAGE_SIZE = 20
private const val CATEGORY_PREFETCH_DISTANCE = 4
private const val ARG_CATEGORY = "category"
private const val ARG_GENRE_ID = "genreId"

internal fun resolveMovieListingSource(savedStateHandle: SavedStateHandle): MovieListingSource? {
    val category = savedStateHandle.get<Category>(ARG_CATEGORY)
    if (category != null) return MovieListingSource.ByCategory(category)
    val genreId = savedStateHandle.get<Int>(ARG_GENRE_ID)
    if (genreId != null) return MovieListingSource.ByGenre(genreId)
    return null
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoryDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val movieRepository: MovieRepository,
) : ViewModel() {
    private val listingSource = combine(
        savedStateHandle.getStateFlow<Category?>(ARG_CATEGORY, null),
        savedStateHandle.getStateFlow<Int?>(ARG_GENRE_ID, null)
    ) { category, genreId ->
        when {
            category != null -> MovieListingSource.ByCategory(category)
            genreId != null -> MovieListingSource.ByGenre(genreId)
            else -> null
        }
    }

    val flow = listingSource
        .filterNotNull()
        .flatMapLatest { source ->
            Pager(
                config = PagingConfig(
                    pageSize = CATEGORY_PAGE_SIZE,
                    initialLoadSize = CATEGORY_PAGE_SIZE,
                    prefetchDistance = CATEGORY_PREFETCH_DISTANCE,
                    enablePlaceholders = false
                ),
                pagingSourceFactory = { MoviePagingSource(movieRepository, source) }
            ).flow
        }
        .cachedIn(viewModelScope)
}