package com.av.movie.presentation.screen.movieDetail

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowOverflow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.toLowerCase
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.av.avmovie.R
import com.av.movie.core.localization.ProvideCurrentAppLocale
import com.av.movie.core.utils.ConfigureSystemBars
import com.av.movie.core.utils.extractYouTubeVideoId
import com.av.movie.core.utils.formatDate
import com.av.movie.core.utils.formatTime
import com.av.movie.core.utils.getCastProfilePath
import com.av.movie.core.utils.getFullBackdropPath
import com.av.movie.core.utils.getFullPosterPath
import com.av.movie.core.utils.isPlayableYouTubeVideo
import com.av.movie.core.utils.openVideoOnYouTube
import com.av.movie.core.utils.resolveCountryDisplayName
import com.av.movie.core.utils.resolveLanguageDisplayName
import com.av.movie.core.utils.resolveMovieHeroImageUrl
import com.av.movie.dataTest.MODEL_CASTS
import com.av.movie.dataTest.MODEL_GLADIATOR_VIDEO
import com.av.movie.dataTest.MODEL_MOVIE_DETAIL
import com.av.movie.dataTest.MODEL_POPULAR_MOVIES
import com.av.movie.domain.analytics.AnalyticsEvent
import com.av.movie.domain.analytics.AnalyticsMovieSources
import com.av.movie.domain.analytics.AnalyticsScreenNames
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.ReviewSource
import com.av.movie.domain.model.Video
import com.av.movie.domain.model.WatchProgress
import com.av.movie.domain.usecase.FullDetailMovie
import com.av.movie.presentation.analytics.LocalAnalyticsTracker
import com.av.movie.presentation.analytics.TrackScreenView
import com.av.movie.presentation.components.DataErrorStateView
import com.av.movie.presentation.components.DataStateView
import com.av.movie.presentation.components.MovieAction
import com.av.movie.presentation.components.MovieInfo
import com.av.movie.presentation.components.MovieItem
import com.av.movie.presentation.components.PrefetchLazyGridImages
import com.av.movie.presentation.components.PrefetchLazyListImages
import com.av.movie.presentation.components.rememberThumbnailImageRequest
import com.av.movie.presentation.navigation.VideoFallbackSource
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.Grey10
import com.av.movie.ui.theme.LocalAVMovieColors
import com.av.movie.ui.theme.White
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

enum class OtherInformationScreen(
    @StringRes val titleRes: Int
) {
    TRAILERS(R.string.movie_detail_tab_trailers),
    MORE_LIKE_THIS(R.string.movie_detail_tab_more_like_this),
    ABOUT(R.string.movie_detail_tab_about)
}

@Composable
fun MovieDetailScreenVM(
    movie: Movie,
    switchedReviewVideoId: String? = null,
    onSwitchedReviewVideoConsumed: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onNavigateToMovieDetail: (Movie) -> Unit = {},
    onNavigateToVideoPlayer: (
        videoId: String,
        title: String,
        subtitle: String,
        movieId: Int,
        movieTitle: String,
        movieTitleEn: String,
        backdropPath: String,
        startSeconds: Float,
        trackProgress: Boolean,
        entrySource: String,
        fallbackSources: List<VideoFallbackSource>
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    viewModel: MovieDetailViewModel = hiltViewModel()
) {
    TrackScreenView(AnalyticsScreenNames.MOVIE_DETAIL)
    val analyticsTracker = LocalAnalyticsTracker.current

    LaunchedEffect(movie.id) {
        viewModel.loadMovieDetail(movie)
    }

    LaunchedEffect(switchedReviewVideoId) {
        val targetVideoId = switchedReviewVideoId
        if (!targetVideoId.isNullOrBlank()) {
            viewModel.selectReviewSourceByVideoId(targetVideoId)
            onSwitchedReviewVideoConsumed()
        }
    }

    val uiState by viewModel.detailMovieState.collectAsStateWithLifecycle()
    val reviewSourcesState by viewModel.reviewSourcesState.collectAsStateWithLifecycle()
    val showAllLanguagesSuggestionPopup by viewModel.showAllLanguagesSuggestionPopup.collectAsStateWithLifecycle()
    val watchProgress by viewModel.watchProgress.collectAsStateWithLifecycle()
    val isSaved by viewModel.isSaved.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isDarkTheme = LocalAVMovieColors.current.isDark
    var isToolbarCollapsed by remember { mutableStateOf(false) }

    ConfigureSystemBars(
        darkStatusBarIcons = if (isToolbarCollapsed) !isDarkTheme else false,
        darkNavigationBarIcons = !isDarkTheme
    )

    val defaultTrailerSubtitle = stringResource(R.string.movie_detail_trailer_default_subtitle)
    var pendingExternalReviewSource by remember { mutableStateOf<ReviewSource?>(null) }

    MovieDetailScreen(
        uiState = uiState,
        reviewSourcesState = reviewSourcesState,
        watchProgress = watchProgress,
        isSaved = isSaved,
        onBackClick = onBackClick,
        onPlayClick = { reviewSource ->
            val videoId = reviewSource.videoId.ifBlank {
                extractYouTubeVideoId(reviewSource.youtubeUrl).orEmpty()
            }
            if (reviewSource.isEmbeddable) {
                if (videoId.isNotBlank()) {
                    val detailMovie = uiState.data?.movieDetail
                    val resolvedMovieId = detailMovie?.id ?: movie.id
                    val resolvedTitle = detailMovie?.title?.ifBlank { movie.title } ?: movie.title
                    val resolvedTitleEn = when {
                        detailMovie?.originalLanguage.equals("en", ignoreCase = true) ->
                            detailMovie?.originalTitle.orEmpty()
                        movie.originalLanguage.equals("en", ignoreCase = true) ->
                            movie.originalTitle
                        else -> ""
                    }
                    val resolvedBackdrop = detailMovie?.backdropPath
                        ?.ifBlank { detailMovie.posterPath }
                        ?: movie.backdropPath.ifBlank { movie.posterPath }
                    val startSeconds = if (hasMatchingWatchProgress(reviewSource, watchProgress)) {
                        watchProgress?.positionSeconds ?: 0f
                    } else {
                        0f
                    }
                    val allSources = reviewSourcesState.sources
                    val currentIdx = allSources.indexOfFirst { it.id == reviewSource.id }
                    val rotatedSources = if (currentIdx >= 0) {
                        allSources.drop(currentIdx + 1) + allSources.take(currentIdx)
                    } else {
                        allSources
                    }
                    val fallbackSources = rotatedSources
                        .filter { it.isEmbeddable }
                        .mapNotNull { source ->
                            val candidateVideoId = source.videoId.ifBlank {
                                extractYouTubeVideoId(source.youtubeUrl).orEmpty()
                            }
                            if (candidateVideoId.isBlank() || candidateVideoId == videoId) {
                                null
                            } else {
                                VideoFallbackSource(
                                    videoId = candidateVideoId,
                                    title = source.title,
                                    subtitle = source.channelName
                                )
                            }
                        }
                        .distinctBy { it.videoId }
                    onNavigateToVideoPlayer(
                        videoId,
                        reviewSource.title,
                        reviewSource.channelName,
                        resolvedMovieId,
                        resolvedTitle,
                        resolvedTitleEn,
                        resolvedBackdrop,
                        startSeconds,
                        true,
                        "movie_detail",
                        fallbackSources
                    )
                }
            } else {
                pendingExternalReviewSource = reviewSource
            }
        },
        onSelectReviewSource = viewModel::selectReviewSource,
        onShowOtherLanguageReviews = viewModel::onShowOtherLanguageReviewsClick,
        onTrailerClick = { video ->
            if (isPlayableYouTubeVideo(video.site, video.key)) {
                val resolvedMovieId = uiState.data?.movieDetail?.id ?: movie.id
                onNavigateToVideoPlayer(
                    video.key,
                    video.name,
                    video.type.ifBlank { defaultTrailerSubtitle },
                    resolvedMovieId,
                    "",
                    "",
                    "",
                    0f,
                    false,
                    "trailer",
                    emptyList()
                )
            }
        },
        onSaveClick = viewModel::toggleSave,
        onRetry = viewModel::retry,
        onNavigateToMovieDetail = onNavigateToMovieDetail,
        onToolbarCollapsedChanged = { isToolbarCollapsed = it }
    )

    pendingExternalReviewSource?.let { source ->
        val resolvedMovieId = uiState.data?.movieDetail?.id ?: movie.id
        val videoId = source.videoId.ifBlank {
            extractYouTubeVideoId(source.youtubeUrl).orEmpty()
        }
        ExternalYouTubeConfirmDialog(
            onConfirm = {
                pendingExternalReviewSource = null
                analyticsTracker.track(
                    AnalyticsEvent.YouTubePopupAction(
                        movieId = resolvedMovieId,
                        videoId = videoId,
                        action = "open_youtube"
                    )
                )
                openVideoOnYouTube(
                    context = context,
                    videoId = videoId,
                    youtubeUrl = source.youtubeUrl
                )
            },
            onDismiss = {
                pendingExternalReviewSource = null
                analyticsTracker.track(
                    AnalyticsEvent.YouTubePopupAction(
                        movieId = resolvedMovieId,
                        videoId = videoId,
                        action = "cancel"
                    )
                )
            }
        )
    }

    if (showAllLanguagesSuggestionPopup) {
        AllLanguagesReviewSuggestionDialog(
            onConfirm = viewModel::onAcceptAllLanguagesSuggestion,
            onDismiss = viewModel::onDismissAllLanguagesSuggestion
        )
    }
}

@Composable
fun MovieDetailScreen(
    uiState: MovieDetailUiState,
    modifier: Modifier = Modifier,
    reviewSourcesState: ReviewSourcesUiState = ReviewSourcesUiState(),
    watchProgress: WatchProgress? = null,
    isSaved: Boolean = false,
    onBackClick: () -> Unit = {},
    onPlayClick: (ReviewSource) -> Unit = {},
    onSelectReviewSource: (String) -> Unit = {},
    onShowOtherLanguageReviews: () -> Unit = {},
    onTrailerClick: (Video) -> Unit = {},
    onSaveClick: () -> Unit = {},
    onRetry: () -> Unit = {},
    onNavigateToMovieDetail: (Movie) -> Unit = {},
    onToolbarCollapsedChanged: (Boolean) -> Unit = {}
) {
    val detail = uiState.data
    val backgroundColor = MaterialTheme.colorScheme.background

    if (detail == null) {
        Box(
            modifier = modifier
                .testTag(TestTags.MOVIE_DETAIL_SCREEN)
                .fillMaxSize()
                .background(backgroundColor)
        ) {
            when (uiState) {
                is MovieDetailUiState.Error -> {
                    DataErrorStateView(
                        errorType = uiState.errorType,
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                else -> {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            MovieDetailPinnedTopBar(
                title = "",
                collapseFraction = 1f,
                onBackClick = onBackClick,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
        return
    }

    val movie = detail.movieDetail
    val density = LocalDensity.current
    val initialToolbarHeightPx = with(density) {
        WindowInsets.statusBars.getTop(this) + 56.dp.roundToPx()
    }
    var collapsedToolbarHeightPx by remember { mutableIntStateOf(initialToolbarHeightPx) }
    var fullHeaderHeightPx by remember { mutableIntStateOf(0) }
    var headerOffsetPx by remember { mutableFloatStateOf(0f) }

    val collapseFraction by remember {
        derivedStateOf {
            val maxCollapse = (fullHeaderHeightPx - collapsedToolbarHeightPx).coerceAtLeast(1)
            val clampedOffset = headerOffsetPx.coerceIn(-maxCollapse.toFloat(), 0f)
            (-clampedOffset / maxCollapse.toFloat()).coerceIn(0f, 1f)
        }
    }

    val isToolbarCollapsed by remember {
        derivedStateOf { collapseFraction >= TOOLBAR_COLLAPSE_THRESHOLD }
    }
    LaunchedEffect(isToolbarCollapsed) {
        onToolbarCollapsedChanged(isToolbarCollapsed)
    }

    fun applyHeaderScrollDelta(delta: Float): Float {
        val maxCollapse = (fullHeaderHeightPx - collapsedToolbarHeightPx).coerceAtLeast(0)
        val oldOffset = headerOffsetPx
        val newOffset = (oldOffset + delta).coerceIn(-maxCollapse.toFloat(), 0f)
        headerOffsetPx = newOffset
        return newOffset - oldOffset
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = available.y
                return if (delta < 0f) Offset(0f, applyHeaderScrollDelta(delta)) else Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val delta = available.y
                return if (delta > 0f) Offset(0f, applyHeaderScrollDelta(delta)) else Offset.Zero
            }
        }
    }

    val headerScrollableState = rememberScrollableState { delta ->
        applyHeaderScrollDelta(delta)
    }

    val pages = remember { OtherInformationScreen.entries.toTypedArray() }
    val pagerState = rememberPagerState(
        pageCount = { pages.size },
        initialPage = 0
    )
    val coroutineScope = rememberCoroutineScope()
    var showReviewSourceSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .testTag(TestTags.MOVIE_DETAIL_SCREEN)
            .fillMaxSize()
            .background(backgroundColor)
            .nestedScroll(nestedScrollConnection)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Collapsing header: Hero + Title/Rating + Play/Save + Genres + Overview + ReviewSource
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                        )
                        if (fullHeaderHeightPx != placeable.height) {
                            fullHeaderHeightPx = placeable.height
                        }
                        val maxCollapse =
                            (placeable.height - collapsedToolbarHeightPx).coerceAtLeast(0)
                        val clampedOffset =
                            headerOffsetPx.coerceIn(-maxCollapse.toFloat(), 0f).roundToInt()
                        val minVisibleHeight =
                            collapsedToolbarHeightPx.coerceAtMost(placeable.height)
                        val visibleHeight = (placeable.height + clampedOffset).coerceIn(
                                minVisibleHeight,
                                placeable.height
                            )
                        layout(placeable.width, visibleHeight) {
                            placeable.placeRelative(0, clampedOffset)
                        }
                    }
                    .scrollable(
                        orientation = Orientation.Vertical, state = headerScrollableState
                    )
            ) {
                MovieDetailHeaderContent(
                    movie = movie,
                    reviewSourcesState = reviewSourcesState,
                    watchProgress = watchProgress,
                    isSaved = isSaved,
                    onPlayClick = {
                        reviewSourcesState.selectedSource?.let(onPlayClick)
                    },
                    onSaveClick = onSaveClick,
                    onChangeReviewSourceClick = {
                        if (reviewSourcesState.sources.isNotEmpty()) {
                            showReviewSourceSheet = true
                        }
                    },
                    onShowOtherLanguageReviewsClick = onShowOtherLanguageReviews
                )
            }

            // Docked 3-Tab bar below the collapsing header / pinned toolbar
            val analyticsTracker = LocalAnalyticsTracker.current
            MovieDetailTabBar(
                pages = pages,
                selectedTabIndex = pagerState.currentPage,
                onTabSelected = { index ->
                    if (index != pagerState.currentPage) {
                        analyticsTracker.track(
                            AnalyticsEvent.MovieDetailTabSelected(
                                movieId = movie.id,
                                tab = pages[index].name.lowercase()
                            )
                        )
                    }
                    coroutineScope.launch {
                        pagerState.scrollToPage(index)
                    }
                },
                modifier = Modifier.scrollable(
                    orientation = Orientation.Vertical,
                    state = headerScrollableState
                )
            )

            // Tab content fills all remaining height down to bottom of screen
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .testTag(TestTags.MOVIE_DETAIL_PAGER)
                    .fillMaxWidth()
                    .weight(1f)
            ) { pageIndex ->
                when (uiState) {
                    is MovieDetailUiState.Loading -> {
                        ScrollableTabContainer(modifier = Modifier.fillMaxSize()) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    is MovieDetailUiState.Error -> {
                        ScrollableTabContainer(modifier = Modifier.fillMaxSize()) {
                            DataErrorStateView(
                                errorType = uiState.errorType,
                                onRetry = onRetry,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    is MovieDetailUiState.Success,
                    MovieDetailUiState.Initial -> {
                        when (pages[pageIndex]) {
                            OtherInformationScreen.TRAILERS -> VideoSection(
                                data = detail.videos.filter {
                                    it.official && it.type.lowercase() == "trailer" && it.site.lowercase() == "youtube"
                                },
                                movieBackdrop = movie.backdropPath.ifBlank { movie.posterPath },
                                onTrailerClick = onTrailerClick,
                                modifier = Modifier.fillMaxSize()
                            )

                            OtherInformationScreen.MORE_LIKE_THIS -> MoreLikeThisSection(
                                recommendations = detail.recommendations,
                                onNavigateToMovieDetail = { clickedMovie ->
                                    analyticsTracker.track(
                                        AnalyticsEvent.MovieCardClick(
                                            movieId = clickedMovie.id,
                                            source = AnalyticsMovieSources.MORE_LIKE_THIS
                                        )
                                    )
                                    onNavigateToMovieDetail(clickedMovie)
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            OtherInformationScreen.ABOUT -> AboutSection(
                                movie = movie,
                                casts = detail.casts,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Pinned Top Toolbar Overlay (Back button sits higher; Title & bg fade in as header collapses)
        MovieDetailPinnedTopBar(
            title = movie.title,
            collapseFraction = collapseFraction,
            onBackClick = onBackClick,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { collapsedToolbarHeightPx = it.height }
        )

        if (showReviewSourceSheet && reviewSourcesState.sources.isNotEmpty()) {
            ReviewSourcePickerBottomSheet(
                sources = reviewSourcesState.sources,
                languageGroups = reviewSourcesState.languageGroups,
                selectedSourceId = reviewSourcesState.selectedSource?.id,
                onSelectSource = { selected ->
                    onSelectReviewSource(selected.id)
                },
                onDismiss = { showReviewSourceSheet = false }
            )
        }
    }
}

@Composable
private fun MovieDetailPinnedTopBar(
    title: String,
    collapseFraction: Float,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val toolbarAlpha = ((collapseFraction - TOOLBAR_COLLAPSE_THRESHOLD) / (1f - TOOLBAR_COLLAPSE_THRESHOLD))
        .coerceIn(0f, 1f)
    val backgroundColor = MaterialTheme.colorScheme.background
    val iconTint = lerp(White, MaterialTheme.colorScheme.onBackground, toolbarAlpha)
    val backButtonScrimAlpha = 0.35f * (1f - toolbarAlpha)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor.copy(alpha = toolbarAlpha))
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = backButtonScrimAlpha))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    tint = iconTint
                )
            }

            if (title.isNotEmpty()) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .alpha(toolbarAlpha)
                )
            }
        }

        if (toolbarAlpha > 0.05f) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f * toolbarAlpha)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieDetailHeaderContent(
    movie: MovieDetail,
    reviewSourcesState: ReviewSourcesUiState,
    watchProgress: WatchProgress?,
    isSaved: Boolean,
    onPlayClick: () -> Unit,
    onSaveClick: () -> Unit,
    onChangeReviewSourceClick: () -> Unit,
    onShowOtherLanguageReviewsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val selectedReview = reviewSourcesState.selectedSource
    val fallbackPosterUrl = remember(movie.posterPath, movie.backdropPath) {
        resolveMovieHeroImageUrl(
            selectedReview = null,
            posterPath = movie.posterPath,
            backdropPath = movie.backdropPath
        )
    }
    val primaryHeroUrl = remember(selectedReview, movie.posterPath, movie.backdropPath) {
        resolveMovieHeroImageUrl(
            selectedReview = selectedReview,
            posterPath = movie.posterPath,
            backdropPath = movie.backdropPath
        )
    }
    var usePosterFallback by remember(primaryHeroUrl) { mutableStateOf(false) }
    val heroImageUrl = if (usePosterFallback) fallbackPosterUrl else primaryHeroUrl

    Column(modifier = modifier.fillMaxWidth()) {
        // Hero image bleeding under status bar (YouTube thumbnail of selected review, fallback to poster)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        ) {
            val heroRequest = rememberThumbnailImageRequest(heroImageUrl)
            val posterPlaceholder = painterResource(id = R.drawable.placeholder_movie_poster)
            AsyncImage(
                model = heroRequest,
                contentDescription = movie.title,
                alignment = Alignment.TopCenter,
                contentScale = ContentScale.Crop,
                onError = {
                    if (!usePosterFallback && primaryHeroUrl != fallbackPosterUrl && fallbackPosterUrl.isNotBlank()) {
                        usePosterFallback = true
                    }
                },
                error = posterPlaceholder,
                placeholder = posterPlaceholder,
                fallback = posterPlaceholder,
                modifier = Modifier
                    .testTag(TestTags.MOVIE_DETAIL_POSTER)
                    .fillMaxSize()
                    .drawWithCache {
                        val topScrim = Brush.verticalGradient(
                            colors = listOf(
                                Grey10.copy(alpha = 0.55f), Color.Transparent
                            ), startY = 0f, endY = size.height * 0.28f
                        )
                        val bottomScrim = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                backgroundColor.copy(alpha = 0.65f),
                                backgroundColor
                            ), startY = size.height * 0.58f, endY = size.height
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(topScrim)
                            drawRect(bottomScrim)
                        }
                    }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            MovieInfo(
                avgRating = movie.voteAverage,
                title = movie.title,
                releaseDate = movie.releaseDate
            )

            Spacer(modifier = Modifier.height(16.dp))

            val playLabelRes = when {
                hasMatchingWatchProgress(selectedReview, watchProgress) ->
                    R.string.movie_action_continue_watching
                else -> R.string.movie_action_play
            }

            MovieAction(
                isSaved = isSaved,
                isPlayEnabled = selectedReview != null,
                playLabel = stringResource(playLabelRes),
                onPlayClick = onPlayClick,
                onSaveClick = onSaveClick
            )

            if (movie.genres.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                FlowRow(
                    modifier = Modifier.testTag(TestTags.MOVIE_DETAIL_GENRES),
                    overflow = FlowRowOverflow.Clip,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    movie.genres.forEach { genre ->
                        GenreChip(
                            name = genre.name,
                            modifier = Modifier.testTag(TestTags.movieDetailGenreChip(genre.name))
                        )
                    }
                }
            }

            if (movie.overview.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Overview(movie = movie)
            }

            Spacer(modifier = Modifier.height(16.dp))

            ReviewSourceSection(
                state = reviewSourcesState,
                onChangeSourceClick = onChangeReviewSourceClick,
                onShowOtherLanguageReviewsClick = onShowOtherLanguageReviewsClick
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MovieDetailTabBar(
    pages: Array<OtherInformationScreen>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accentGradient = LocalAVMovieColors.current.accentGradient
    TabRow(
        selectedTabIndex = selectedTabIndex,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.testTag(TestTags.MOVIE_DETAIL_TAB_ROW),
        divider = {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        },
        indicator = { tabPositions ->
            if (selectedTabIndex < tabPositions.size) {
                Box(
                    modifier = Modifier
                        .tabIndicatorOffset(tabPositions[selectedTabIndex])
                        .height(3.dp)
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(accentGradient)
                )
            }
        }
    ) {
        pages.forEachIndexed { idx, tab ->
            val tabSelected = selectedTabIndex == idx
            Tab(
                selected = tabSelected,
                modifier = Modifier.testTag(TestTags.movieDetailTab(tab.name)),
                onClick = { onTabSelected(idx) }
            ) {
                Text(
                    text = stringResource(tab.titleRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 14.dp),
                    style = TextStyle(
                        brush = if (tabSelected) accentGradient else null,
                        fontSize = 14.sp,
                        fontWeight = if (tabSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
fun GenreChip(
    name: String,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalAVMovieColors.current

    Text(
        text = name,
        modifier = modifier
            .border(
                width = 1.dp, brush = extendedColors.accentGradient, shape = RoundedCornerShape(50)
            )
            .clip(RoundedCornerShape(50))
            .background(color = extendedColors.accentSoftTint)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        style = TextStyle(
            brush = extendedColors.accentGradient,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    )
}

@Composable
fun VideoSection(
    data: List<Video>,
    movieBackdrop: String,
    modifier: Modifier = Modifier,
    onTrailerClick: (Video) -> Unit = {}
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    if (data.isEmpty()) {
        ScrollableTabContainer(modifier = modifier) {
            DataStateView(
                iconRes = R.drawable.ic_state_empty,
                title = stringResource(R.string.movie_detail_empty_trailers),
                description = stringResource(R.string.movie_detail_empty_trailers_description),
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.testTag(TestTags.MOVIE_DETAIL_VIDEOS_LIST),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 24.dp + navBarBottom
        )
    ) {
        items(
            count = data.size,
            key = { data[it].id }
        ) { idx ->
            TrailerItem(
                data = data[idx],
                backdrop = movieBackdrop,
                onTrailerClick = onTrailerClick,
                modifier = Modifier.testTag(TestTags.movieDetailVideoItem(data[idx].id))
            )
        }
    }
}

@Composable
fun MoreLikeThisSection(
    recommendations: List<Movie>,
    onNavigateToMovieDetail: (Movie) -> Unit,
    modifier: Modifier = Modifier
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    if (recommendations.isEmpty()) {
        ScrollableTabContainer(modifier = modifier) {
            DataStateView(
                iconRes = R.drawable.ic_state_empty,
                title = stringResource(R.string.movie_detail_empty_similar),
                description = stringResource(R.string.movie_detail_empty_similar_description),
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val gridState = rememberLazyGridState()
    PrefetchLazyGridImages(
        gridState = gridState,
        itemCount = recommendations.size,
        imageUrlAt = { getFullPosterPath(recommendations[it].posterPath) }
    )

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 24.dp + navBarBottom
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.testTag(TestTags.MOVIE_DETAIL_MORE_LIKE_THIS_GRID)
    ) {
        items(
            count = recommendations.size,
            key = { recommendations[it].id },
            contentType = { "movie_poster" }
        ) { idx ->
            MovieItem(
                movie = recommendations[idx],
                titleColor = MaterialTheme.colorScheme.onBackground,
                onNavigateToMovieDetail = onNavigateToMovieDetail
            )
        }
    }
}

@Composable
fun AboutSection(
    casts: List<Cast>,
    movie: MovieDetail,
    modifier: Modifier = Modifier
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val configuration = LocalConfiguration.current
    val displayLocale = configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
    val countryDisplay = resolveCountryDisplayName(
        countryCode = movie.countryCode,
        fallbackCountry = movie.country,
        displayLocale = displayLocale
    )
    val yearDisplay = formatDate("yyyy", movie.releaseDate).ifBlank { "--" }
    val durationDisplay = if (movie.duration > 0) {
        stringResource(R.string.movie_detail_duration_format, movie.duration / 60, movie.duration % 60)
    } else {
        "--"
    }
    val languageDisplay = resolveLanguageDisplayName(
        languageCode = movie.originalLanguage,
        displayLocale = displayLocale
    )

    val aboutData = listOf(
        Triple("Country", R.string.movie_detail_about_country, countryDisplay),
        Triple("Year", R.string.movie_detail_about_year, yearDisplay),
        Triple("Duration", R.string.movie_detail_about_duration, durationDisplay),
        Triple("Language", R.string.movie_detail_about_language, languageDisplay)
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier
            .testTag(TestTags.MOVIE_DETAIL_ABOUT_GRID)
            .fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 24.dp + navBarBottom
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(
            count = aboutData.size,
            key = { aboutData[it].first }
        ) {
            val (tagKey, labelRes, value) = aboutData[it]
            AboutItem(
                title = stringResource(labelRes),
                description = value,
                modifier = Modifier.testTag(TestTags.movieDetailAboutItem(tagKey))
            )
        }

        if (casts.isNotEmpty()) {
            item(
                span = { GridItemSpan(2) },
                content = {
                    Text(
                        text = stringResource(R.string.movie_detail_casts),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .testTag(TestTags.MOVIE_DETAIL_CASTS_TITLE)
                            .padding(top = 6.dp)
                    )
                }
            )

            item(
                span = { GridItemSpan(2) },
                content = {
                    Casts(casts)
                }
            )
        }
    }
}

@Composable
fun Casts(
    casts: List<Cast>,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    PrefetchLazyListImages(
        listState = listState,
        itemCount = casts.size,
        imageUrlAt = { getCastProfilePath(casts[it].profilePath) }
    )

    LazyRow(
        state = listState,
        modifier = modifier.testTag(TestTags.MOVIE_DETAIL_CASTS_LIST),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            count = casts.size,
            key = { "${casts[it].id}_${casts[it].creditId}" },
            contentType = { "cast" },
            itemContent = {
                CastItem(
                    cast = casts[it],
                    modifier = Modifier
                        .testTag(TestTags.movieDetailCastItem(casts[it].id))
                        .width(120.dp)
                )
            }
        )
    }
}

@Composable
fun CastItem(
    cast: Cast,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
    ) {
        val castRequest = rememberThumbnailImageRequest(getCastProfilePath(cast.profilePath))
        val castPlaceholder = painterResource(id = R.drawable.placeholder_cast)
        AsyncImage(
            model = castRequest,
            placeholder = castPlaceholder,
            error = castPlaceholder,
            fallback = castPlaceholder,
            contentDescription = cast.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(138f / 175f)
                .clip(RoundedCornerShape(10.dp))
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = cast.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = cast.character,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AboutItem(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = description,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
fun Overview(
    movie: MovieDetail,
    modifier: Modifier = Modifier
) {
    val lengthThreshold = 160
    val shouldShowMore = movie.overview.length > lengthThreshold

    var showFullText by remember { mutableStateOf(false) }

    val description = if (showFullText || !shouldShowMore) {
        movie.overview
    } else {
        "${movie.overview.take(lengthThreshold).trimEnd()}..."
    }

    val action = " " + stringResource(
        if (showFullText) R.string.movie_detail_show_less else R.string.movie_detail_view_more
    )

    Column(
        modifier = modifier
    ) {
        Text(
            text = buildAnnotatedString {
                append(description)
                if (shouldShowMore) {
                    withStyle(
                        style = SpanStyle(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        pushLink(LinkAnnotation.Clickable(action) {
                            showFullText = !showFullText
                        })
                        append(action)
                        pop()
                    }
                }
            },
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier.testTag(TestTags.MOVIE_DETAIL_OVERVIEW)
        )
    }
}

@Composable
fun TrailerItem(
    data: Video,
    backdrop: String,
    modifier: Modifier = Modifier,
    onTrailerClick: (Video) -> Unit = {}
) {
    val createdTime = formatTrailerPublishedAt(data.publishedAt)
    val isPlayable = isPlayableYouTubeVideo(data.site, data.key)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isPlayable) {
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onTrailerClick(data) }
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(148.dp)
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(12.dp))
        ) {
            val trailerRequest = rememberThumbnailImageRequest(getFullBackdropPath(backdrop))
            val backdropPlaceholder = painterResource(id = R.drawable.placeholder_movie_backdrop)
            AsyncImage(
                model = trailerRequest,
                contentDescription = data.name,
                placeholder = backdropPlaceholder,
                error = backdropPlaceholder,
                fallback = backdropPlaceholder,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(White.copy(alpha = 0.9f))
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.movie_detail_play_trailer),
                    tint = Grey10,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(start = 14.dp)
                .weight(1f)
        ) {
            Text(
                text = data.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (createdTime.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = createdTime,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AllLanguagesReviewSuggestionDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    ProvideCurrentAppLocale {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = modifier.testTag(TestTags.MOVIE_DETAIL_ALL_LANGUAGES_POPUP),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = stringResource(R.string.review_source_all_languages_popup_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.review_source_all_languages_popup_message),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag(TestTags.MOVIE_DETAIL_ALL_LANGUAGES_POPUP_DISMISS)
                ) {
                    Text(
                        text = stringResource(R.string.review_source_all_languages_popup_dismiss),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirm,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = White
                    ),
                    modifier = Modifier.testTag(TestTags.MOVIE_DETAIL_ALL_LANGUAGES_POPUP_CONFIRM)
                ) {
                    Text(
                        text = stringResource(R.string.review_source_all_languages_popup_confirm),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}

@Composable
private fun ExternalYouTubeConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    ProvideCurrentAppLocale {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = modifier.testTag(TestTags.MOVIE_DETAIL_YOUTUBE_POPUP),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = stringResource(R.string.movie_detail_youtube_popup_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.movie_detail_youtube_popup_message),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag(TestTags.MOVIE_DETAIL_YOUTUBE_POPUP_DISMISS)
                ) {
                    Text(
                        text = stringResource(R.string.common_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirm,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = White
                    ),
                    modifier = Modifier.testTag(TestTags.MOVIE_DETAIL_YOUTUBE_POPUP_CONFIRM)
                ) {
                    Text(
                        text = stringResource(R.string.movie_action_open_youtube),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}

@Composable
private fun ScrollableTabContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = navBarBottom)
    ) {
        item(key = "scrollable_tab_content") {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillParentMaxSize(),
                content = content
            )
        }
    }
}

private const val TOOLBAR_COLLAPSE_THRESHOLD = 0.72f

private val previewDetailReviewSources = ReviewSourcesUiState(
    sources = listOf(
        ReviewSource(
            id = "review_1",
            title = "Review Gladiator II: Phân tích cốt truyện & Điểm sáng",
            channelName = "Phê Phim",
            youtubeUrl = "https://www.youtube.com/watch?v=_ZBYN01c7OM",
            videoId = "_ZBYN01c7OM"
        )
    ),
    selectedSourceId = "review_1"
)

@Preview(showBackground = true)
@Composable
fun MovieDetailScreenDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        MovieDetailScreen(
            uiState = MovieDetailUiState.Success(
                successData = FullDetailMovie(
                    movieDetail = MODEL_MOVIE_DETAIL.copy(country = "United States"),
                    casts = MODEL_CASTS,
                    videos = MODEL_GLADIATOR_VIDEO,
                    recommendations = MODEL_POPULAR_MOVIES
                )
            ),
            reviewSourcesState = previewDetailReviewSources
        )
    }
}

@Preview(showBackground = true)
@Composable
fun MovieDetailScreenLightPreview() {
    AVMovieTheme(darkTheme = false) {
        MovieDetailScreen(
            uiState = MovieDetailUiState.Success(
                successData = FullDetailMovie(
                    movieDetail = MODEL_MOVIE_DETAIL.copy(country = "United States"),
                    casts = MODEL_CASTS,
                    videos = MODEL_GLADIATOR_VIDEO,
                    recommendations = MODEL_POPULAR_MOVIES
                )
            ),
            reviewSourcesState = previewDetailReviewSources
        )
    }
}