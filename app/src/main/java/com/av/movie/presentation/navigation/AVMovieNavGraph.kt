package com.av.movie.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.av.movie.domain.model.VipAccessState
import com.av.movie.domain.model.VipFeature
import com.av.movie.presentation.components.LocalVipAccess
import com.av.movie.presentation.screen.categoryDetail.CategoryDetailScreenVM
import com.av.movie.presentation.screen.home.titleRes
import com.av.movie.presentation.screen.main.MainScreen
import com.av.movie.presentation.screen.movieDetail.MovieDetailScreenVM
import com.av.movie.presentation.screen.search.SearchScreenVM
import com.av.movie.presentation.screen.videoPlayer.VideoPlayerScreenVM
import kotlin.reflect.typeOf

@Composable
fun AVMovieNavGraph() {
    val navController = rememberNavController()
    val vipAccess = LocalVipAccess.current
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = currentBackStackEntry?.destination
    val isMainTopDestination = currentDestination == null || currentDestination.hasRoute<Main>()
    val canNavigateBack = currentBackStackEntry != null && navController.previousBackStackEntry != null

    NavHost(
        navController = navController,
        startDestination = Main,
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(SCREEN_TRANSITION_DURATION_MS)
            )
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(SCREEN_TRANSITION_DURATION_MS)
            )
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(SCREEN_TRANSITION_DURATION_MS)
            )
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(SCREEN_TRANSITION_DURATION_MS)
            )
        }
    ) {

        composable<Main> {
            MainScreen(
                isActiveDestination = isMainTopDestination,
                onNavigateMovieDetail = { movie ->
                    navController.navigate(MovieDetail(movie.toNavPayload()))
                },
                onNavigateToSearch = {
                    navController.navigate(Search)
                },
                onNavigateToCategoryDetail = { category ->
                    navController.navigate(CategoryDetail(category))
                },
                onNavigateToGenreDetail = { genre ->
                    navController.navigate(
                        GenreDetail(
                            genreId = genre.id,
                            genreName = genre.name
                        )
                    )
                },
                onNavigateToContinueWatching = { progress ->
                    if (progress.movieId > 0) {
                        navController.navigate(MovieDetail(progress.toMovie().toNavPayload()))
                    }
                    navController.navigate(
                        VideoPlayer(
                            videoId = progress.videoId,
                            title = progress.movieTitle,
                            subtitle = "",
                            movieId = progress.movieId,
                            movieTitle = progress.movieTitle,
                            movieTitleEn = progress.movieTitleEn,
                            backdropPath = progress.backdropPath,
                            startSeconds = progress.positionSeconds,
                            trackProgress = true,
                            entrySource = "continue_watching"
                        )
                    )
                }
            )
        }

        composable<CategoryDetail> { backStackEntry ->
            val route = backStackEntry.toRoute<CategoryDetail>()
            CategoryDetailScreenVM(
                title = stringResource(route.category.titleRes()),
                onNavigatingUp = { navController.navigateUp() },
                onNavigateToMovieDetail = { movie ->
                    navController.navigate(MovieDetail(movie.toNavPayload()))
                }
            )
        }

        composable<GenreDetail> { backStackEntry ->
            val route = backStackEntry.toRoute<GenreDetail>()
            CategoryDetailScreenVM(
                title = route.genreName,
                onNavigatingUp = { navController.navigateUp() },
                onNavigateToMovieDetail = { movie ->
                    navController.navigate(MovieDetail(movie.toNavPayload()))
                }
            )
        }

        composable<Search> {
            SearchScreenVM(
                onNavigateBack = { navController.navigateUp() },
                onNavigateToMovieDetail = { movie ->
                    navController.navigate(MovieDetail(movie.toNavPayload()))
                }
            )
        }

        composable<MovieDetail>(
            typeMap = mapOf(typeOf<MovieNavPayload>() to MovieNavType)
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<MovieDetail>()
            val switchedReviewVideoId by backStackEntry.savedStateHandle
                .getStateFlow<String?>(SWITCHED_REVIEW_VIDEO_ID_KEY, null)
                .collectAsStateWithLifecycle()
            MovieDetailScreenVM(
                movie = route.movie.toDomain(),
                switchedReviewVideoId = switchedReviewVideoId,
                onSwitchedReviewVideoConsumed = {
                    backStackEntry.savedStateHandle.remove<String>(SWITCHED_REVIEW_VIDEO_ID_KEY)
                },
                onBackClick = { navController.navigateUp() },
                onNavigateToMovieDetail = { selectedMovie ->
                    navController.navigate(MovieDetail(selectedMovie.toNavPayload()))
                },
                onNavigateToVideoPlayer = {
                        videoId,
                        title,
                        subtitle,
                        movieId,
                        movieTitle,
                        movieTitleEn,
                        backdropPath,
                        startSeconds,
                        trackProgress,
                        entrySource,
                        fallbackSources ->
                    navController.navigate(
                        VideoPlayer(
                            videoId = videoId,
                            title = title,
                            subtitle = subtitle,
                            movieId = movieId,
                            movieTitle = movieTitle,
                            movieTitleEn = movieTitleEn,
                            backdropPath = backdropPath,
                            startSeconds = startSeconds,
                            trackProgress = trackProgress,
                            entrySource = entrySource,
                            fallbackSourcesEncoded = encodeFallbackSources(fallbackSources)
                        )
                    )
                }
            )
        }

        composable<VideoPlayer> { backStackEntry ->
            val route = backStackEntry.toRoute<VideoPlayer>()
            VideoPlayerScreenVM(
                videoId = route.videoId,
                title = route.title,
                subtitle = route.subtitle,
                movieId = route.movieId,
                movieTitle = route.movieTitle,
                movieTitleEn = route.movieTitleEn,
                backdropPath = route.backdropPath,
                startSeconds = route.startSeconds,
                trackProgress = route.trackProgress,
                entrySource = route.entrySource,
                fallbackSources = decodeFallbackSources(route.fallbackSourcesEncoded),
                onActiveVideoChanged = { activeVideoId ->
                    if (route.trackProgress && activeVideoId != route.videoId) {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(SWITCHED_REVIEW_VIDEO_ID_KEY, activeVideoId)
                    }
                },
                onBackClick = { navController.navigateUp() }
            )
        }
    }

    // Intercept system back with a standard BackHandler when PREDICTIVE_BACK is not granted,
    // preventing NavHost's PredictiveBackHandler scrub animation for non-VIP users.
    BackHandler(
        enabled = shouldInterceptBackWithoutPredictiveAnimation(
            vipAccess = vipAccess,
            canNavigateBack = canNavigateBack
        )
    ) {
        navController.navigateUp()
    }
}

internal fun shouldInterceptBackWithoutPredictiveAnimation(
    vipAccess: VipAccessState,
    canNavigateBack: Boolean,
    isHostActive: Boolean = true
): Boolean = isHostActive && canNavigateBack && !vipAccess.hasAccess(VipFeature.PREDICTIVE_BACK)

private const val SCREEN_TRANSITION_DURATION_MS = 300
private const val SWITCHED_REVIEW_VIDEO_ID_KEY = "switched_review_video_id"