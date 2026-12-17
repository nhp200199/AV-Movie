package com.av.movie.presentation.screen.movieDetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.av.movie.core.network.DataErrorType
import com.av.movie.core.network.INetworkManager
import com.av.movie.core.network.networkReconnections
import com.av.movie.core.network.toDataErrorType
import com.av.movie.core.network.toErrorCode
import com.av.movie.core.utils.extractYouTubeVideoId
import com.av.movie.data.model.ResultData
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsTracker
import com.av.movie.domain.analytics.NoOpAnalyticsTracker
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.ReviewLanguageMode
import com.av.movie.domain.model.ReviewLanguageSectionType
import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.model.ReviewSourceLanguageGroup
import com.av.movie.domain.model.SavedMovie
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.model.matchesLanguage
import com.av.movie.domain.model.normalizeLanguageCode
import com.av.movie.domain.model.prioritizePlayable
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.ReviewLanguageRepository
import com.av.movie.domain.repository.ReviewRepository
import com.av.movie.domain.repository.SavedMovieRepository
import com.av.movie.domain.repository.WatchProgressRepository
import com.av.movie.domain.usecase.FullDetailMovie
import com.av.movie.domain.usecase.GetFullDetailMovieUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class MovieDetailUiState(val data: FullDetailMovie?) {
    data object Initial : MovieDetailUiState(null)
    class Loading(d: FullDetailMovie? = null) : MovieDetailUiState(d)
    class Success(successData: FullDetailMovie) : MovieDetailUiState(successData)
    class Error(
        d: FullDetailMovie? = null,
        val errorType: DataErrorType = DataErrorType.API,
        val errorCode: String? = null
    ) : MovieDetailUiState(d)
}

data class ReviewSourcesUiState(
    val isLoading: Boolean = false,
    val sources: List<ReviewSource> = emptyList(),
    val languageGroups: List<ReviewSourceLanguageGroup> = emptyList(),
    val selectedSourceId: String? = null,
    val hasOtherLanguageSources: Boolean = false,
    val otherLanguageCount: Int = 0,
    val errorMessage: String? = null,
    val errorType: DataErrorType? = null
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
    preserveExistingSelection: Boolean,
    preferredVideoId: String? = null,
    appLanguage: AppLanguage = AppLanguage.DEFAULT,
    reviewLanguageMode: ReviewLanguageMode = ReviewLanguageMode.ALL_LANGUAGES,
    allowOtherLanguages: Boolean = false
): ReviewSourcesUiState {
    val matchingSources = sources.filter { it.matchesLanguage(appLanguage) }.prioritizePlayable()
    val otherSources = sources.filterNot { it.matchesLanguage(appLanguage) }.prioritizePlayable()
    val includeOtherLanguages =
        reviewLanguageMode == ReviewLanguageMode.ALL_LANGUAGES || allowOtherLanguages

    if (!includeOtherLanguages && matchingSources.isEmpty() && otherSources.isNotEmpty()) {
        return ReviewSourcesUiState(
            isLoading = false,
            sources = emptyList(),
            languageGroups = emptyList(),
            selectedSourceId = null,
            hasOtherLanguageSources = true,
            otherLanguageCount = otherSources.size,
            errorMessage = null,
            errorType = null
        )
    }

    val groups = buildList {
        if (matchingSources.isNotEmpty()) {
            add(
                ReviewSourceLanguageGroup(
                    sectionType = ReviewLanguageSectionType.APP_LANGUAGE,
                    languageCode = appLanguage.code,
                    sources = matchingSources
                )
            )
        }
        if (includeOtherLanguages && otherSources.isNotEmpty()) {
            val distinctOtherCodes = otherSources
                .map { normalizeLanguageCode(it.language) }
                .filter { it.isNotEmpty() }
                .distinct()
            add(
                ReviewSourceLanguageGroup(
                    sectionType = ReviewLanguageSectionType.OTHER_LANGUAGE,
                    languageCode = distinctOtherCodes.singleOrNull(),
                    sources = otherSources
                )
            )
        }
    }

    val orderedSources = groups.flatMap { it.sources }
    val nextSelectedId = when {
        preserveExistingSelection && orderedSources.any { it.id == previousSelectedId } ->
            previousSelectedId

        !preferredVideoId.isNullOrBlank() ->
            orderedSources.firstOrNull { source ->
                source.isEmbeddable &&
                    source.videoId.ifBlank { extractYouTubeVideoId(source.youtubeUrl).orEmpty() } == preferredVideoId
            }?.id ?: orderedSources.firstOrNull()?.id

        else -> orderedSources.firstOrNull()?.id
    }
    return ReviewSourcesUiState(
        isLoading = false,
        sources = orderedSources,
        languageGroups = groups,
        selectedSourceId = nextSelectedId,
        hasOtherLanguageSources = false,
        otherLanguageCount = 0,
        errorMessage = null,
        errorType = null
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
class MovieDetailViewModel internal constructor(
    private val getFullDetailMovieUseCase: GetFullDetailMovieUseCase,
    private val reviewRepository: ReviewRepository,
    private val watchProgressRepository: WatchProgressRepository,
    private val savedMovieRepository: SavedMovieRepository,
    private val networkManager: INetworkManager,
    private val languageRepository: LanguageRepository = DefaultLanguageRepository,
    private val reviewLanguageRepository: ReviewLanguageRepository = DefaultReviewLanguageRepository,
    private val analyticsTracker: AnalyticsTracker = NoOpAnalyticsTracker,
    private val clock: () -> Long = System::currentTimeMillis,
    private val coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    @Inject
    constructor(
        getFullDetailMovieUseCase: GetFullDetailMovieUseCase,
        reviewRepository: ReviewRepository,
        watchProgressRepository: WatchProgressRepository,
        savedMovieRepository: SavedMovieRepository,
        networkManager: INetworkManager,
        languageRepository: LanguageRepository,
        reviewLanguageRepository: ReviewLanguageRepository,
        analyticsTracker: AnalyticsTracker
    ) : this(
        getFullDetailMovieUseCase = getFullDetailMovieUseCase,
        reviewRepository = reviewRepository,
        watchProgressRepository = watchProgressRepository,
        savedMovieRepository = savedMovieRepository,
        networkManager = networkManager,
        languageRepository = languageRepository,
        reviewLanguageRepository = reviewLanguageRepository,
        analyticsTracker = analyticsTracker,
        clock = System::currentTimeMillis,
        coroutineScopeOverride = null
    )

    private val scope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    private val _detailMovieState = MutableStateFlow<MovieDetailUiState>(MovieDetailUiState.Initial)
    val detailMovieState = _detailMovieState.asStateFlow()

    private val _reviewSourcesState = MutableStateFlow(ReviewSourcesUiState())
    val reviewSourcesState = _reviewSourcesState.asStateFlow()

    private val _showAllLanguagesSuggestionPopup = MutableStateFlow(false)
    val showAllLanguagesSuggestionPopup: StateFlow<Boolean> = _showAllLanguagesSuggestionPopup.asStateFlow()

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
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val isSaved: StateFlow<Boolean> = selectedMovieId
        .flatMapLatest { movieId ->
            if (movieId == null || movieId <= 0) {
                flowOf(false)
            } else {
                savedMovieRepository.observeIsSaved(movieId)
            }
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    private var loadedMovieId: Int? = null
    private var currentMovie: Movie? = null
    private var hasLoadedDetailForCurrentMovie: Boolean = false
    private var hasLoadedReviewsForCurrentMovie: Boolean = false
    private var rawReviewSources: List<ReviewSource> = emptyList()
    private var lastSavedWatchVideoId: String? = null
    private var allowOtherLanguagesForCurrentMovie: Boolean = false
    private var loadJob: Job? = null
    private var reviewLoadJob: Job? = null

    init {
        scope.launch {
            networkManager.observeIsNetworkConnected()
                .networkReconnections()
                .collect {
                    val movie = currentMovie ?: return@collect
                    val detailError = _detailMovieState.value as? MovieDetailUiState.Error
                    if (!hasLoadedDetailForCurrentMovie && detailError?.errorType == DataErrorType.NETWORK) {
                        fetchMovieDetail(movie)
                    }
                    val currentReviewState = _reviewSourcesState.value
                    if (
                        !hasLoadedReviewsForCurrentMovie &&
                        !currentReviewState.isLoading &&
                        currentReviewState.errorType == DataErrorType.NETWORK
                    ) {
                        loadReviewSources(movie = movie, preserveSelection = true)
                    }
                }
        }

        scope.launch {
            combine(
                languageRepository.currentLanguage,
                reviewLanguageRepository.reviewLanguageMode
            ) { _, _ -> Unit }
                .drop(1)
                .collect {
                    if (hasLoadedReviewsForCurrentMovie) {
                        recomputeReviewSources(preserveSelection = true)
                    }
                }
        }
    }

    fun loadMovieDetail(movie: Movie, forceRefresh: Boolean = false) {
        val isSameMovie = loadedMovieId == movie.id
        if (!forceRefresh && isSameMovie && _detailMovieState.value is MovieDetailUiState.Success) {
            return
        }

        if (!isSameMovie) {
            hasLoadedDetailForCurrentMovie = false
            hasLoadedReviewsForCurrentMovie = false
            rawReviewSources = emptyList()
            lastSavedWatchVideoId = null
            allowOtherLanguagesForCurrentMovie = false
            _showAllLanguagesSuggestionPopup.value = false
        }

        loadedMovieId = movie.id
        selectedMovieId.value = movie.id
        currentMovie = movie

        fetchMovieDetail(movie)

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
        val currentState = _reviewSourcesState.value
        val previousSelectedId = currentState.selectedSourceId
        val updatedState = currentState.withSelectedSource(sourceId)
        _reviewSourcesState.value = updatedState
        if (sourceId != previousSelectedId) {
            val position = updatedState.sources.indexOfFirst { it.id == sourceId }
            if (position >= 0) {
                val source = updatedState.sources[position]
                analyticsTracker.track(
                    AnalyticsEvent.ReviewSourceSwitched(
                        movieId = loadedMovieId ?: currentMovie?.id ?: -1,
                        channelName = source.channelName,
                        isEmbeddable = source.isEmbeddable,
                        position = position
                    )
                )
            }
        }
    }

    fun selectReviewSourceByVideoId(videoId: String) {
        if (videoId.isBlank()) return
        lastSavedWatchVideoId = videoId
        val currentState = _reviewSourcesState.value
        val matched = currentState.sources.firstOrNull { source ->
            source.isEmbeddable &&
                source.videoId.ifBlank { extractYouTubeVideoId(source.youtubeUrl).orEmpty() } == videoId
        } ?: currentState.sources.firstOrNull { source ->
            source.videoId.ifBlank { extractYouTubeVideoId(source.youtubeUrl).orEmpty() } == videoId
        }
        if (matched != null) {
            _reviewSourcesState.value = currentState.withSelectedSource(matched.id)
        }
    }

    fun onShowOtherLanguageReviewsClick() {
        allowOtherLanguagesForCurrentMovie = true
        recomputeReviewSources(preserveSelection = false)
        if (!reviewLanguageRepository.hasShownAllLanguagesPrompt()) {
            reviewLanguageRepository.markAllLanguagesPromptShown()
            _showAllLanguagesSuggestionPopup.value = true
        }
    }

    fun onAcceptAllLanguagesSuggestion() {
        _showAllLanguagesSuggestionPopup.value = false
        if (reviewLanguageRepository.reviewLanguageMode.value != ReviewLanguageMode.ALL_LANGUAGES) {
            reviewLanguageRepository.setReviewLanguageMode(ReviewLanguageMode.ALL_LANGUAGES)
            analyticsTracker.track(
                AnalyticsEvent.SettingChanged(
                    settingKey = "review_language",
                    newValue = ReviewLanguageMode.ALL_LANGUAGES.code
                )
            )
        }
    }

    fun onDismissAllLanguagesSuggestion() {
        _showAllLanguagesSuggestionPopup.value = false
    }

    fun toggleSave() {
        val detail = _detailMovieState.value.data?.movieDetail
        val movie = currentMovie
        val movieId = detail?.id ?: movie?.id ?: return
        val currentlySaved = isSaved.value

        scope.launch {
            if (currentlySaved) {
                savedMovieRepository.unsaveMovie(movieId)
            } else {
                val savedMovie = SavedMovie(
                    movieId = movieId,
                    title = detail?.title?.ifBlank { movie?.title.orEmpty() }
                        ?: movie?.title.orEmpty(),
                    posterPath = detail?.posterPath?.ifBlank { movie?.posterPath.orEmpty() }
                        ?: movie?.posterPath.orEmpty(),
                    backdropPath = detail?.backdropPath?.ifBlank { movie?.backdropPath.orEmpty() }
                        ?: movie?.backdropPath.orEmpty(),
                    voteAverage = detail?.voteAverage ?: movie?.voteAverage ?: 0.0,
                    releaseDate = detail?.releaseDate?.ifBlank { movie?.releaseDate.orEmpty() }
                        ?: movie?.releaseDate.orEmpty(),
                    savedAtMillis = clock()
                )
                savedMovieRepository.saveMovie(savedMovie)
            }
            analyticsTracker.track(
                AnalyticsEvent.MovieSaveToggled(
                    movieId = movieId,
                    isSaved = !currentlySaved,
                    source = "movie_detail"
                )
            )
        }
    }

    private fun fetchMovieDetail(movie: Movie) {
        val previewData = movie.toPreviewFullDetail()
        _detailMovieState.value = MovieDetailUiState.Loading(previewData)

        loadJob?.cancel()
        loadJob = scope.launch {
            when (val result = getFullDetailMovieUseCase(movie.id)) {
                is ResultData.Success -> {
                    val fetched = result.data
                    val mergedDetail = fetched.movieDetail.copy(
                        genres = fetched.movieDetail.genres.ifEmpty { previewData.movieDetail.genres },
                        overview = fetched.movieDetail.overview.ifBlank { previewData.movieDetail.overview },
                        posterPath = fetched.movieDetail.posterPath.ifBlank { previewData.movieDetail.posterPath },
                        backdropPath = fetched.movieDetail.backdropPath.ifBlank { previewData.movieDetail.backdropPath }
                    )
                    hasLoadedDetailForCurrentMovie = true
                    _detailMovieState.value = MovieDetailUiState.Success(
                        fetched.copy(movieDetail = mergedDetail)
                    )
                }

                else -> {
                    _detailMovieState.value = MovieDetailUiState.Error(
                        d = previewData,
                        errorType = result.toDataErrorType() ?: DataErrorType.API,
                        errorCode = result.toErrorCode()
                    )
                }
            }
        }
    }

    private fun loadReviewSources(
        movie: Movie,
        preserveSelection: Boolean
    ) {
        _reviewSourcesState.value = if (preserveSelection) {
            _reviewSourcesState.value.copy(isLoading = true, errorMessage = null, errorType = null)
        } else {
            ReviewSourcesUiState(isLoading = true)
        }

        reviewLoadJob?.cancel()
        reviewLoadJob = scope.launch {
            when (val result = reviewRepository.getReviewSources(movie.id, movie.title)) {
                is ResultData.Success -> {
                    hasLoadedReviewsForCurrentMovie = true
                    rawReviewSources = result.data
                    if (result.data.isEmpty()) {
                        analyticsTracker.track(
                            AnalyticsEvent.ReviewSourcesEmpty(
                                movieId = movie.id,
                                movieTitle = movie.title
                            )
                        )
                    }
                    lastSavedWatchVideoId = watchProgressRepository.getProgressByMovieId(movie.id)?.videoId
                        ?: lastSavedWatchVideoId
                    recomputeReviewSources(preserveSelection = preserveSelection)
                }

                is ResultData.ApiError -> {
                    _reviewSourcesState.value = if (preserveSelection) {
                        _reviewSourcesState.value.copy(
                            isLoading = false,
                            errorMessage = result.body,
                            errorType = DataErrorType.API
                        )
                    } else {
                        ReviewSourcesUiState(
                            isLoading = false,
                            errorMessage = result.body,
                            errorType = DataErrorType.API
                        )
                    }
                }

                is ResultData.OperationError -> {
                    val errorMsg = result.exception.message ?: "Failed to load review sources"
                    val errorType = result.exception.toDataErrorType()
                    _reviewSourcesState.value = if (preserveSelection) {
                        _reviewSourcesState.value.copy(
                            isLoading = false,
                            errorMessage = errorMsg,
                            errorType = errorType
                        )
                    } else {
                        ReviewSourcesUiState(
                            isLoading = false,
                            errorMessage = errorMsg,
                            errorType = errorType
                        )
                    }
                }
            }
        }
    }

    private fun recomputeReviewSources(preserveSelection: Boolean) {
        _reviewSourcesState.value = resolveReviewSourcesOnSuccess(
            sources = rawReviewSources,
            previousSelectedId = _reviewSourcesState.value.selectedSourceId,
            preserveExistingSelection = preserveSelection,
            preferredVideoId = lastSavedWatchVideoId,
            appLanguage = languageRepository.currentLanguage.value,
            reviewLanguageMode = reviewLanguageRepository.reviewLanguageMode.value,
            allowOtherLanguages = allowOtherLanguagesForCurrentMovie
        )
    }

    private object DefaultLanguageRepository : LanguageRepository {
        override val currentLanguage: StateFlow<AppLanguage> =
            MutableStateFlow(AppLanguage.DEFAULT).asStateFlow()

        override fun setLanguage(language: AppLanguage) = Unit
    }

    private object DefaultReviewLanguageRepository : ReviewLanguageRepository {
        override val reviewLanguageMode: StateFlow<ReviewLanguageMode> =
            MutableStateFlow(ReviewLanguageMode.DEFAULT).asStateFlow()

        override fun setReviewLanguageMode(mode: ReviewLanguageMode) = Unit
        override fun hasShownAllLanguagesPrompt(): Boolean = false
        override fun markAllLanguagesPromptShown() = Unit
    }
}