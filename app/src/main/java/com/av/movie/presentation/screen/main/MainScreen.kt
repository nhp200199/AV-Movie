package com.av.movie.presentation.screen.main

import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.BottomNavigation
import androidx.compose.material.BottomNavigationItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navigation
import androidx.navigation.toRoute
import com.av.avmovie.R
import com.av.movie.domain.model.Movie
import com.av.movie.presentation.navigation.CategoryDetail
import com.av.movie.presentation.navigation.Download
import com.av.movie.presentation.navigation.Explore
import com.av.movie.presentation.navigation.ExploreNested
import com.av.movie.presentation.navigation.Favourites
import com.av.movie.presentation.navigation.FavouritesNested
import com.av.movie.presentation.navigation.GenreDetail
import com.av.movie.presentation.navigation.Home
import com.av.movie.presentation.navigation.NestedHome
import com.av.movie.presentation.navigation.Setting
import com.av.movie.presentation.screen.archive.ArchiveScreen
import com.av.movie.presentation.screen.categoryDetail.CategoryDetailScreenVM
import com.av.movie.presentation.screen.downloadMovie.DownloadMovieScreen
import com.av.movie.presentation.screen.explore.ExploreScreenVM
import com.av.movie.presentation.screen.explore.ExploreViewModel
import com.av.movie.presentation.screen.home.HomeScreenVM
import com.av.movie.presentation.screen.home.titleRes
import com.av.movie.presentation.screen.setting.SettingScreenVM
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.Blue90
import com.av.movie.ui.theme.Cyan90
import com.av.movie.core.utils.sharedViewModel
import com.google.accompanist.systemuicontroller.rememberSystemUiController

data class TopLevelRoute<T: Any>(
    val tagKey: String,
    @StringRes val labelRes: Int,
    val route: T,
    val icon: ImageVector
)

val topLevelScreens = listOf(
    TopLevelRoute("Home", R.string.nav_home, NestedHome, Icons.Filled.Home),
    TopLevelRoute("Explore", R.string.nav_explore, ExploreNested, Icons.Filled.Search),
    TopLevelRoute("Favourites", R.string.nav_favourites, Favourites, Icons.Filled.Favorite),
    TopLevelRoute("Setting", R.string.nav_setting, Setting, Icons.Filled.Settings)
)

@Composable
fun MainScreen(
    onNavigateMovieDetail: (Movie) -> Unit,
    onNavigateToSearch: () -> Unit = {}
) {
    val systemUiController = rememberSystemUiController()
    val isDarkTheme = isSystemInDarkTheme()
    val navHostController = rememberNavController()
    val navBackStackEntry by navHostController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isHomeDestination = currentDestination == null || currentDestination.hasRoute<Home>()
    val scaffoldBackgroundColor = MaterialTheme.colorScheme.background
    val bottomBarSurfaceColor = MaterialTheme.colorScheme.surface
    val selectedIconTint = MaterialTheme.colorScheme.onSurface
    val unselectedIconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)

    SideEffect {
        systemUiController.setStatusBarColor(
            color = if (isHomeDestination) Color.Transparent else scaffoldBackgroundColor,
            darkIcons = if (isHomeDestination) false else !isDarkTheme
        )
        systemUiController.setNavigationBarColor(
            color = bottomBarSurfaceColor,
            darkIcons = !isDarkTheme
        )
    }

    Scaffold(
        containerColor = scaffoldBackgroundColor,
        bottomBar = {
            BottomNavigation(
                backgroundColor = bottomBarSurfaceColor,
                modifier = Modifier
                    .testTag(TestTags.MAIN_BOTTOM_BAR)
                    .background(bottomBarSurfaceColor)
                    .navigationBarsPadding()
            ) {
                val currentRoute = currentDestination?.route

                Log.d("TAG", "MainScreen: $currentRoute")

                topLevelScreens.forEach { topLevelRoute ->
                    val isSelected
                        = currentDestination?.hierarchy?.any { it.hasRoute(topLevelRoute.route::class) }
                            ?: false
                    BottomNavigationItem(
                        modifier = Modifier.testTag(TestTags.navTab(topLevelRoute.tagKey)),
                        selected = isSelected,
                        onClick = {
                            navHostController.navigate(topLevelRoute.route) {
                                // Pop up to the start destination of the graph to
                                // avoid building up a large stack of destinations
                                // on the back stack as users select items
                                popUpTo(navHostController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                // Avoid multiple copies of the same destination when
                                // re-selecting the same item
                                launchSingleTop = true
                                // Restore state when reselecting a previously selected item
                                restoreState = true
                            }
                        },
                        icon = {
                            val modifier = if (isSelected) {
                                val brush = Brush.verticalGradient(
                                    listOf(
                                        Cyan90,
                                        Blue90,
                                    )
                                )

                                Modifier
                                    .graphicsLayer(alpha = 0.99f)
                                    .drawWithCache {
                                        onDrawWithContent {
                                            drawContent()
                                            drawRect(brush, blendMode = BlendMode.SrcAtop)
                                        }
                                    }
                            } else {
                                Modifier
                            }
                            Icon(
                                topLevelRoute.icon,
                                contentDescription = stringResource(topLevelRoute.labelRes),
                                tint = if (isSelected) selectedIconTint else unselectedIconTint,
                                modifier = modifier
                            )
                        },
                        selectedContentColor = selectedIconTint,
                        unselectedContentColor = unselectedIconTint
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentTopPadding = Modifier
            .fillMaxSize()
            .background(scaffoldBackgroundColor)
            .padding(top = innerPadding.calculateTopPadding())
        NavHost(
            navController = navHostController,
            startDestination = NestedHome,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {

            navigation<NestedHome>(startDestination = Home) {
                composable<Home> {
                    HomeScreenVM(
                        onNavigateToCategoryDetail = { category ->
                            navHostController.navigate(CategoryDetail(category))
                        },
                        onNavigateToGenreDetail = { genre ->
                            navHostController.navigate(
                                GenreDetail(
                                    genreId = genre.id,
                                    genreName = genre.name
                                )
                            )
                        },
                        onNavigateToMovieDetail = onNavigateMovieDetail
                    )
                }

                composable<CategoryDetail> { backStackEntry ->
                    val categoryDetail = backStackEntry.toRoute<CategoryDetail>()

                    Box(modifier = contentTopPadding) {
                        CategoryDetailScreenVM(
                            title = stringResource(categoryDetail.category.titleRes()),
                            onNavigatingUp = {
                                navHostController.navigateUp()
                            },
                            onNavigateToMovieDetail = {
                                onNavigateMovieDetail(it)
                            }
                        )
                    }
                }

                composable<GenreDetail> { backStackEntry ->
                    val genreDetail = backStackEntry.toRoute<GenreDetail>()

                    Box(modifier = contentTopPadding) {
                        CategoryDetailScreenVM(
                            title = genreDetail.genreName,
                            onNavigatingUp = {
                                navHostController.navigateUp()
                            },
                            onNavigateToMovieDetail = {
                                onNavigateMovieDetail(it)
                            }
                        )
                    }
                }
            }

            navigation<ExploreNested>(startDestination = Explore) {
                composable<Explore> { entry ->
                    val viewModel = entry.sharedViewModel<ExploreViewModel>(navHostController)

                    ExploreScreenVM(
                        vm = viewModel,
                        onNavigateToMovieDetail = onNavigateMovieDetail,
                        onNavigateToSearchScreen = onNavigateToSearch
                    )
                }
            }

            navigation<FavouritesNested>(startDestination = Favourites) {
                composable<Favourites> {
                    Box(modifier = contentTopPadding) {
                        ArchiveScreen(
                            onNavigateToDownload = {
                                navHostController.navigate(Download)
                            }
                        )
                    }
                }

                composable<Download> {
                    Box(modifier = contentTopPadding) {
                        DownloadMovieScreen {
                            navHostController.navigateUp()
                        }
                    }
                }
            }
            composable<Setting> {
                Box(modifier = contentTopPadding) {
                    SettingScreenVM()
                }
            }
        }
    }
}