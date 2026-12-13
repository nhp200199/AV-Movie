package com.av.movie.presentation.screen.main

import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navigation
import com.av.avmovie.R
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.WatchProgress
import com.av.movie.presentation.navigation.Explore
import com.av.movie.presentation.navigation.ExploreNested
import com.av.movie.presentation.navigation.Favourites
import com.av.movie.presentation.navigation.FavouritesNested
import com.av.movie.presentation.navigation.Home
import com.av.movie.presentation.navigation.NestedHome
import com.av.movie.presentation.navigation.Setting
import com.av.movie.presentation.screen.archive.ArchiveScreenVM
import com.av.movie.presentation.screen.explore.ExploreScreenVM
import com.av.movie.presentation.screen.explore.ExploreViewModel
import com.av.movie.presentation.screen.home.HomeScreenVM
import com.av.movie.presentation.screen.setting.SettingScreenVM
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.LocalAVMovieColors
import com.av.movie.core.utils.sharedViewModel
import com.google.accompanist.systemuicontroller.rememberSystemUiController

sealed interface TopLevelIcon {
    data class Vector(val imageVector: ImageVector) : TopLevelIcon
    data class Drawable(@DrawableRes val resId: Int) : TopLevelIcon
}

data class TopLevelRoute<T: Any>(
    val tagKey: String,
    @StringRes val labelRes: Int,
    val route: T,
    val icon: TopLevelIcon
)

val topLevelScreens = listOf(
    TopLevelRoute("Home", R.string.nav_home, NestedHome, TopLevelIcon.Vector(Icons.Filled.Home)),
    TopLevelRoute("Explore", R.string.nav_explore, ExploreNested, TopLevelIcon.Vector(Icons.Filled.Search)),
    TopLevelRoute("Saved", R.string.nav_saved, Favourites, TopLevelIcon.Drawable(R.drawable.ic_bookmark_filled)),
    TopLevelRoute("Setting", R.string.nav_setting, Setting, TopLevelIcon.Vector(Icons.Filled.Settings))
)

@Composable
fun MainScreen(
    onNavigateMovieDetail: (Movie) -> Unit,
    onNavigateToSearch: () -> Unit = {},
    onNavigateToCategoryDetail: (Category) -> Unit = {},
    onNavigateToGenreDetail: (Genre) -> Unit = {},
    onNavigateToDownload: () -> Unit = {},
    onNavigateToContinueWatching: (WatchProgress) -> Unit = {}
) {
    val systemUiController = rememberSystemUiController()
    val extendedColors = LocalAVMovieColors.current
    val isDarkTheme = extendedColors.isDark
    val navHostController = rememberNavController()
    val navBackStackEntry by navHostController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isHomeDestination = currentDestination == null || currentDestination.hasRoute<Home>()
    val scaffoldBackgroundColor = MaterialTheme.colorScheme.background
    val bottomBarSurfaceColor = MaterialTheme.colorScheme.surface
    val selectedIconTint = MaterialTheme.colorScheme.onSurface
    val unselectedIconTint = extendedColors.textMuted

    val applySystemBars by rememberUpdatedState {
        systemUiController.setStatusBarColor(
            color = if (isHomeDestination) Color.Transparent else scaffoldBackgroundColor,
            darkIcons = if (isHomeDestination) false else !isDarkTheme
        )
        systemUiController.setNavigationBarColor(
            color = bottomBarSurfaceColor,
            darkIcons = !isDarkTheme
        )
    }

    SideEffect {
        applySystemBars()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                applySystemBars()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        containerColor = scaffoldBackgroundColor,
        bottomBar = {
            Column(
                modifier = Modifier
                    .background(bottomBarSurfaceColor)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline
                )
                NavigationBar(
                    containerColor = bottomBarSurfaceColor,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    modifier = Modifier
                        .height(56.dp)
                        .testTag(TestTags.MAIN_BOTTOM_BAR)
                ) {
                    val currentRoute = currentDestination?.route

                    Log.d("TAG", "MainScreen: $currentRoute")

                    topLevelScreens.forEach { topLevelRoute ->
                        val isSelected =
                            currentDestination?.hierarchy?.any { it.hasRoute(topLevelRoute.route::class) }
                                ?: false
                        NavigationBarItem(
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
                                    val brush = extendedColors.accentVerticalGradient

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
                                when (val icon = topLevelRoute.icon) {
                                    is TopLevelIcon.Vector -> {
                                        Icon(
                                            imageVector = icon.imageVector,
                                            contentDescription = stringResource(topLevelRoute.labelRes),
                                            tint = if (isSelected) selectedIconTint else unselectedIconTint,
                                            modifier = modifier
                                        )
                                    }

                                    is TopLevelIcon.Drawable -> {
                                        Icon(
                                            painter = painterResource(id = icon.resId),
                                            contentDescription = stringResource(topLevelRoute.labelRes),
                                            tint = if (isSelected) selectedIconTint else unselectedIconTint,
                                            modifier = modifier
                                        )
                                    }
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = selectedIconTint,
                                unselectedIconColor = unselectedIconTint,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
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
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None }
        ) {

            navigation<NestedHome>(startDestination = Home) {
                composable<Home> {
                    HomeScreenVM(
                        onNavigateToCategoryDetail = onNavigateToCategoryDetail,
                        onNavigateToGenreDetail = onNavigateToGenreDetail,
                        onNavigateToMovieDetail = onNavigateMovieDetail
                    )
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
                        ArchiveScreenVM(
                            onNavigateToContinueWatching = onNavigateToContinueWatching,
                            onNavigateToMovieDetail = onNavigateMovieDetail
                        )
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