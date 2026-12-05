package com.av.movie.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.av.movie.presentation.screen.main.MainScreen
import com.av.movie.presentation.screen.movieDetail.MovieDetailScreenVM
import com.av.movie.presentation.screen.search.SearchScreenVM
import com.av.movie.presentation.screen.videoPlayer.VideoPlayerScreen
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import kotlin.reflect.typeOf

const val MOVIE_ID_ARGUMENT_KEY = "movieId"

@Composable
fun AVMovieNavGraph() {
    val systemUiController = rememberSystemUiController()

    LaunchedEffect(key1 = systemUiController) {
        systemUiController.isNavigationBarVisible = true
//        systemUiController.systemBarsInteractionBehavior = SYSTEM_BARS_INTERACTION_BEHAVIOR_STICKY
    }

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Main
    ) {

        composable<Main> {
            MainScreen(
                onNavigateMovieDetail = { movie ->
                    navController.navigate(MovieDetail(movie.toNavPayload()))
                },
                onNavigateToSearch = {
                    navController.navigate(Search)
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
            MovieDetailScreenVM(
                movie = route.movie.toDomain(),
                onBackClick = { navController.navigateUp() },
                onNavigateToMovieDetail = { selectedMovie ->
                    navController.navigate(MovieDetail(selectedMovie.toNavPayload()))
                },
                onNavigateToVideoPlayer = { videoId, title, subtitle ->
                    navController.navigate(
                        VideoPlayer(
                            videoId = videoId,
                            title = title,
                            subtitle = subtitle
                        )
                    )
                }
            )
        }

        composable<VideoPlayer> { backStackEntry ->
            val route = backStackEntry.toRoute<VideoPlayer>()
            VideoPlayerScreen(
                videoId = route.videoId,
                title = route.title,
                subtitle = route.subtitle,
                onBackClick = { navController.navigateUp() }
            )
        }
    }
}