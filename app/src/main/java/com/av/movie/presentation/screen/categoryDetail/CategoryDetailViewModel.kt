package com.av.movie.presentation.screen.categoryDetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import com.av.movie.core.network.DataErrorType
import com.av.movie.core.network.INetworkManager
import com.av.movie.core.network.networkReconnections
import com.av.movie.core.network.toDataErrorType
import com.av.movie.data.paging.MoviePagingSource
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.MovieListingSource
import com.av.movie.domain.repository.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.shareIn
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

internal fun shouldAutoRetryPagingOnReconnect(
    refreshState: LoadState,
    appendState: LoadState
): Boolean {
    val refreshIsNetworkError =
        (refreshState as? LoadState.Error)?.error?.toDataErrorType() == DataErrorType.NETWORK
    val appendIsNetworkError =
        (appendState as? LoadState.Error)?.error?.toDataErrorType() == DataErrorType.NETWORK
    return refreshIsNetworkError || appendIsNetworkError
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoryDetailViewModel internal constructor(
    savedStateHandle: SavedStateHandle,
    private val movieRepository: MovieRepository,
    networkManager: INetworkManager,
    private val coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        movieRepository: MovieRepository,
        networkManager: INetworkManager
    ) : this(savedStateHandle, movieRepository, networkManager, null)

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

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
        .cachedIn(scope)

    val networkReconnected: SharedFlow<Unit> = networkManager
        .observeIsNetworkConnected()
        .networkReconnections()
        .shareIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            replay = 0
        )
}