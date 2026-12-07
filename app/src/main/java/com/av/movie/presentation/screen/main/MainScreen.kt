package com.av.movie.presentation.screen.main

import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.presentation.navigation.CategoryDetail
import com.av.movie.presentation.navigation.CountryFilter
import com.av.movie.presentation.navigation.Download
import com.av.movie.presentation.navigation.Explore
import com.av.movie.presentation.navigation.ExploreFilter
import com.av.movie.presentation.navigation.ExploreNested
import com.av.movie.presentation.navigation.Favourites
import com.av.movie.presentation.navigation.FavouritesNested
import com.av.movie.presentation.navigation.GenreDetail
import com.av.movie.presentation.navigation.GenreFilter
import com.av.movie.presentation.navigation.Home
import com.av.movie.presentation.navigation.NestedHome
import com.av.movie.presentation.navigation.Setting
import com.av.movie.presentation.navigation.YearFilter
import com.av.movie.presentation.screen.archive.ArchiveScreen
import com.av.movie.presentation.screen.categoryDetail.CategoryDetailScreenVM
import com.av.movie.presentation.screen.downloadMovie.DownloadMovieScreen
import com.av.movie.presentation.screen.explore.CountryFilterScreen
import com.av.movie.presentation.screen.explore.ExploreFilterScreen
import com.av.movie.presentation.screen.explore.ExploreScreenVM
import com.av.movie.presentation.screen.explore.ExploreViewModel
import com.av.movie.presentation.screen.explore.Filter
import com.av.movie.presentation.screen.explore.GenreFilterScreen
import com.av.movie.presentation.screen.explore.YearFilterScreen
import com.av.movie.presentation.screen.home.HomeScreenVM
import com.av.movie.presentation.screen.home.titleRes
import com.av.movie.presentation.screen.setting.SettingScreenVM
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.Blue90
import com.av.movie.ui.theme.Cyan90
import com.av.movie.ui.theme.Grey10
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
    val systemBarColor = MaterialTheme.colorScheme.primary
    val isDarkTheme = isSystemInDarkTheme()
    val navHostController = rememberNavController()
    val navBackStackEntry by navHostController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isHomeDestination = currentDestination == null || currentDestination.hasRoute<Home>()
    val isCategoryListingDestination = currentDestination?.hasRoute<CategoryDetail>() == true ||
        currentDestination?.hasRoute<GenreDetail>() == true
    val isSettingDestination = currentDestination?.hasRoute<Setting>() == true
    val isTopSurfaceDestination = isCategoryListingDestination || isSettingDestination
    val isThemeAwareDestination = isHomeDestination || isTopSurfaceDestination

    val scaffoldBackgroundColor = if (isThemeAwareDestination) {
        MaterialTheme.colorScheme.background
    } else {
        Grey10
    }
    val bottomBarSurfaceColor = if (isThemeAwareDestination) {
        MaterialTheme.colorScheme.surface
    } else {
        Grey10
    }
    val selectedIconTint = if (isThemeAwareDestination) {
        MaterialTheme.colorScheme.onSurface
    } else {
        Color.White
    }
    val unselectedIconTint = if (isThemeAwareDestination) {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    } else {
        Color.White.copy(alpha = 0.7f)
    }

    SideEffect {
        systemUiController.setStatusBarColor(
            color = when {
                isHomeDestination -> Color.Transparent
                isTopSurfaceDestination -> bottomBarSurfaceColor
                else -> systemBarColor
            },
            darkIcons = if (isTopSurfaceDestination) !isDarkTheme else false
        )
        systemUiController.setNavigationBarColor(
            color = bottomBarSurfaceColor,
            darkIcons = if (isThemeAwareDestination) !isDarkTheme else false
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
        val navHostModifier = if (isHomeDestination) {
            Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        } else {
            Modifier.padding(innerPadding)
        }
        NavHost(
            navController = navHostController,
            startDestination = NestedHome,
            modifier = navHostModifier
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

                composable<GenreDetail> { backStackEntry ->
                    val genreDetail = backStackEntry.toRoute<GenreDetail>()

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

            navigation<ExploreNested>(startDestination = Explore) {
                composable<Explore> { entry ->
                    val viewModel = entry.sharedViewModel<ExploreViewModel>(navHostController)

                    ExploreScreenVM(
                        vm = viewModel,
                        onNavigateExploreFilterScreen = {
                            navHostController.navigate(ExploreFilter)
                        },
                        onNavigateToMovieDetail = onNavigateMovieDetail,
                        onNavigateToSearchScreen = onNavigateToSearch
                    )
                }
                composable<ExploreFilter> { entry ->
                    val viewModel = entry.sharedViewModel<ExploreViewModel>(navHostController)
                    val filterState by viewModel.mergedSortFilterData.collectAsStateWithLifecycle()

                    ExploreFilterScreen(
                        sortFilterData = filterState,
                        onBackClick = { navHostController.navigateUp() },
                        onNavigateToFilterScreen = { filterName ->
                            when (filterName) {
                                Filter.GENRE -> navHostController.navigate(GenreFilter)
                                Filter.COUNTRY -> navHostController.navigate(CountryFilter)
                                Filter.YEAR -> navHostController.navigate(YearFilter)
                            }
                        },
                        onReset = { viewModel.resetAllSortFilter() },
                        onSortSelected = { viewModel.sortBy(it) }
                    )
                }

                composable<YearFilter> { entry ->
                    val viewModel = entry.sharedViewModel<ExploreViewModel>(navHostController)
                    val filterState by viewModel.mergedSortFilterData.collectAsStateWithLifecycle()
                    val availableYear by viewModel.years.collectAsStateWithLifecycle()

                    YearFilterScreen(
                        availableYear = availableYear,
                        selectedYear = filterState.year,
                        onYearSelected = { viewModel.filterByYear(it) },
                        onReset = { viewModel.filterByYear(null) },
                        onNavigateUp = { navHostController.navigateUp() }
                    )
                }

                composable<GenreFilter> { entry ->
                    val viewModel = entry.sharedViewModel<ExploreViewModel>(navHostController)
                    val filterState by viewModel.mergedSortFilterData.collectAsStateWithLifecycle()
                    val availableGenres by viewModel.genres.collectAsStateWithLifecycle()

                    GenreFilterScreen(
                        availableGenres = availableGenres.map { Genre(it, it.toString()) },
                        selectedGenres = filterState.genre,
                        onGenreSelected = { viewModel.toggleGenre(it.id) },
                        onReset = { viewModel.resetGenreFilter() },
                        onNavigateUp = { navHostController.navigateUp() }
                    )
                }

                composable<CountryFilter> { entry ->
                    val viewModel = entry.sharedViewModel<ExploreViewModel>(navHostController)
                    val filterState by viewModel.mergedSortFilterData.collectAsStateWithLifecycle()
                    val availableCountries by viewModel.countries.collectAsStateWithLifecycle()

                    CountryFilterScreen(
                        availableCountries = availableCountries,
                        selectedCountry = filterState.country,
                        onCountrySelected = { viewModel.filterByCountry(it) },
                        onReset = { viewModel.filterByCountry(null) },
                        onNavigateUp = { navHostController.navigateUp() }
                    )
                }
            }

            navigation<FavouritesNested>(startDestination = Favourites) {
                composable<Favourites> {
                    ArchiveScreen(
                        onNavigateToDownload = {
                            navHostController.navigate(Download)
                        }
                    )
                }

                composable<Download> {
                    DownloadMovieScreen {
                        navHostController.navigateUp()
                    }
                }
            }
            composable<Setting> {
                SettingScreenVM()
            }
        }
    }
}