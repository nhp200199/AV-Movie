package com.av.movie.presentation.screen.movieDetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.core.utils.extractYouTubeVideoId
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.repository.ReviewRepository
import com.av.movie.domain.repository.WatchProgressRepository
import com.av.movie.domain.usecase.FullDetailMovie
import com.av.movie.domain.usecase.GetFullDetailMovieUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class MovieDetailUiState(val data: FullDetailMovie?) {
    data object Initial : MovieDetailUiState(null)
    class Loading(d: FullDetailMovie? = null) : MovieDetailUiState(d)
    class Success(successData: FullDetailMovie) : MovieDetailUiState(successData)
    class Error(d: FullDetailMovie? = null) : MovieDetailUiState(d)
}

data class ReviewSourcesUiState(
    val isLoading: Boolean = false,
    val sources: List<ReviewSource> = emptyList(),
    val selectedSourceId: String? = null,
    val errorMessage: String? = null
) {
    val selectedSource: ReviewSource?
        get() = sources.firstOrNull { it.id == selectedSourceId } ?: sources.firstOrNull()

    fun withSelectedSource(sourceId: String): ReviewSourcesUiState {
        if (sources.none { it.id == sourceId }) return this
        return copy(selectedSourceId = sourceId)
    }
}

fun resolveReviewSourcesOnSuccess(
    sources: List<ReviewSource>,
    previousSelectedId: String?,
    preserveExistingSelection: Boolean
): ReviewSourcesUiState {
    val nextSelectedId = if (preserveExistingSelection && sources.any { it.id == previousSelectedId }) {
        previousSelectedId
    } else {
        sources.firstOrNull()?.id
    }
    return ReviewSourcesUiState(
        isLoading = false,
        sources = sources,
        selectedSourceId = nextSelectedId,
        errorMessage = null
    )
}

fun hasMatchingWatchProgress(
    selectedReview: ReviewSource?,
    watchProgress: WatchProgress?
): Boolean {
    if (selectedReview == null || !selectedReview.isEmbeddable) return false
    if (watchProgress == null || watchProgress.positionSeconds <= 0f) return false
    val selectedVideoId = selectedReview.videoId.ifBlank {
        extractYouTubeVideoId(selectedReview.youtubeUrl).orEmpty()
    }
    return selectedVideoId.isNotBlank() && selectedVideoId == watchProgress.videoId
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MovieDetailViewModel @Inject constructor(
    private val getFullDetailMovieUseCase: GetFullDetailMovieUseCase,
    private val reviewRepository: ReviewRepository,
    private val watchProgressRepository: WatchProgressRepository
) : ViewModel() {

    private val _detailMovieState = MutableStateFlow<MovieDetailUiState>(MovieDetailUiState.Initial)
    val detailMovieState = _detailMovieState.asStateFlow()

    private val _reviewSourcesState = MutableStateFlow(ReviewSourcesUiState())
    val reviewSourcesState = _reviewSourcesState.asStateFlow()

    private val selectedMovieId = MutableStateFlow<Int?>(null)
    val watchProgress: StateFlow<WatchProgress?> = selectedMovieId
        .flatMapLatest { movieId ->
            if (movieId == null || movieId <= 0) {
                flowOf(null)
            } else {
                watchProgressRepository.observeProgressByMovieId(movieId)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    private var loadedMovieId: Int? = null
    private var currentMovie: Movie? = null
    private var savedOverride: Boolean? = null
    private var loadJob: Job? = null
    private var reviewLoadJob: Job? = null

    fun loadMovieDetail(movie: Movie, forceRefresh: Boolean = false) {
        val isSameMovie = loadedMovieId == movie.id
        if (!forceRefresh && isSameMovie && _detailMovieState.value is MovieDetailUiState.Success) {
            return
        }

        if (!isSameMovie) {
            savedOverride = null
        }
        loadedMovieId = movie.id
        selectedMovieId.value = movie.id
        currentMovie = movie

        val previewData = applySavedOverride(movie.toPreviewFullDetail())
        _detailMovieState.value = MovieDetailUiState.Loading(previewData)

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            when (val result = getFullDetailMovieUseCase(movie.id)) {
                is ResultData.Success -> {
                    val fetched = result.data
                    val mergedDetail = fetched.movieDetail.copy(
                        genres = fetched.movieDetail.genres.ifEmpty { previewData.movieDetail.genres },
                        overview = fetched.movieDetail.overview.ifBlank { previewData.movieDetail.overview },
                        posterPath = fetched.movieDetail.posterPath.ifBlank { previewData.movieDetail.posterPath },
                        backdropPath = fetched.movieDetail.backdropPath.ifBlank { previewData.movieDetail.backdropPath },
                        isFavorite = savedOverride ?: fetched.movieDetail.isFavorite
                    )
                    _detailMovieState.value = MovieDetailUiState.Success(
                        fetched.copy(movieDetail = mergedDetail)
                    )
                }

                else -> {
                    _detailMovieState.value = MovieDetailUiState.Error(
                        applySavedOverride(previewData)
                    )
                }
            }
        }

        val shouldLoadReviews = forceRefresh || !isSameMovie ||
            (_reviewSourcesState.value.sources.isEmpty() && !_reviewSourcesState.value.isLoading)
        if (shouldLoadReviews) {
            loadReviewSources(movie = movie, preserveSelection = isSameMovie)
        }
    }

    fun retry() {
        currentMovie?.let { loadMovieDetail(it, forceRefresh = true) }
    }

    fun selectReviewSource(sourceId: String) {
        _reviewSourcesState.value = _reviewSourcesState.value.withSelectedSource(sourceId)
    }

    fun toggleSave() {
        val currentData = _detailMovieState.value.data ?: return
        val nextSaved = !(savedOverride ?: currentData.movieDetail.isFavorite)
        savedOverride = nextSaved

        val updatedData = currentData.copy(
            movieDetail = currentData.movieDetail.copy(isFavorite = nextSaved)
        )
        _detailMovieState.value = when (_detailMovieState.value) {
            is MovieDetailUiState.Success -> MovieDetailUiState.Success(updatedData)
            is MovieDetailUiState.Loading -> MovieDetailUiState.Loading(updatedData)
            is MovieDetailUiState.Error -> MovieDetailUiState.Error(updatedData)
            MovieDetailUiState.Initial -> MovieDetailUiState.Initial
        }
    }

    private fun loadReviewSources(
        movie: Movie,
        preserveSelection: Boolean
    ) {
        _reviewSourcesState.value = if (preserveSelection) {
            _reviewSourcesState.value.copy(isLoading = true, errorMessage = null)
        } else {
            ReviewSourcesUiState(isLoading = true)
        }

        reviewLoadJob?.cancel()
        reviewLoadJob = viewModelScope.launch {
            when (val result = reviewRepository.getReviewSources(movie.id, movie.title)) {
                is ResultData.Success -> {
                    _reviewSourcesState.value = resolveReviewSourcesOnSuccess(
                        sources = result.data,
                        previousSelectedId = _reviewSourcesState.value.selectedSourceId,
                        preserveExistingSelection = preserveSelection
                    )
                }

                is ResultData.ApiError -> {
                    _reviewSourcesState.value = if (preserveSelection) {
                        _reviewSourcesState.value.copy(isLoading = false, errorMessage = result.body)
                    } else {
                        ReviewSourcesUiState(isLoading = false, errorMessage = result.body)
                    }
                }

                is ResultData.OperationError -> {
                    val errorMsg = result.exception.message ?: "Failed to load review sources"
                    _reviewSourcesState.value = if (preserveSelection) {
                        _reviewSourcesState.value.copy(isLoading = false, errorMessage = errorMsg)
                    } else {
                        ReviewSourcesUiState(isLoading = false, errorMessage = errorMsg)
                    }
                }
            }
        }
    }

    private fun applySavedOverride(fullDetail: FullDetailMovie): FullDetailMovie {
        val override = savedOverride ?: return fullDetail
        return fullDetail.copy(
            movieDetail = fullDetail.movieDetail.copy(isFavorite = override)
        )
    }
}
