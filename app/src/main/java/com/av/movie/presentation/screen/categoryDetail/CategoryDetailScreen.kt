package com.av.movie.presentation.screen.categoryDetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.av.avmovie.R
import com.av.movie.core.utils.getFullPosterPath
import com.av.movie.dataTest.MODEL_POPULAR_MOVIES
import com.av.movie.domain.model.Movie
import com.av.movie.presentation.components.MovieItem
import com.av.movie.presentation.components.PrefetchLazyGridImages
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.LocalAVMovieColors
import com.av.movie.ui.theme.White
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import kotlinx.coroutines.flow.flowOf

@Composable
fun CategoryDetailScreenVM(
    title: String,
    onNavigatingUp: () -> Unit,
    onNavigateToMovieDetail: (Movie) -> Unit,
    viewmodel: CategoryDetailViewModel = hiltViewModel()
) {
    val flowState = viewmodel.flow.collectAsLazyPagingItems()
    val isDarkTheme = LocalAVMovieColors.current.isDark
    val backgroundColor = MaterialTheme.colorScheme.background
    val systemUiController = rememberSystemUiController()

    SideEffect {
        systemUiController.setStatusBarColor(
            color = backgroundColor,
            darkIcons = !isDarkTheme
        )
        systemUiController.setNavigationBarColor(
            color = backgroundColor,
            darkIcons = !isDarkTheme
        )
    }

    CategoryDetailScreen(
        pagingState = flowState,
        title = title,
        onNavigatingUp = onNavigatingUp,
        onNavigateToMovieDetail = onNavigateToMovieDetail
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailScreen(
    pagingState: LazyPagingItems<Movie>,
    title: String,
    onNavigatingUp: () -> Unit,
    onNavigateToMovieDetail: (Movie) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .testTag(TestTags.CATEGORY_DETAIL_SCREEN)
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        CenterAlignedTopAppBar(
            title = {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag(TestTags.CATEGORY_DETAIL_TITLE)
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onNavigatingUp,
                    modifier = Modifier.testTag(TestTags.CATEGORY_DETAIL_BACK_BUTTON)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.common_back)
                    )
                }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                titleContentColor = MaterialTheme.colorScheme.onBackground
            )
        )

        PaginatedCategoryWrapper(
            pagingState = pagingState,
            onNavigateToMovieDetail = onNavigateToMovieDetail,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

@Composable
fun PaginatedCategoryWrapper(
    pagingState: LazyPagingItems<Movie>,
    onNavigateToMovieDetail: (Movie) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
    ) {
        when (pagingState.loadState.refresh) {
            is LoadState.Loading -> {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            is LoadState.Error -> {
                InitialLoadErrorContainer(
                    onRetry = { pagingState.retry() },
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            is LoadState.NotLoading -> {
                if (pagingState.itemCount == 0) {
                    EmptyCategoryContainer(
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    PaginatedCategory(
                        pagingState = pagingState,
                        onNavigateToMovieDetail = onNavigateToMovieDetail,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
fun InitialLoadErrorContainer(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.category_detail_error_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.category_detail_error_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = White
            ),
            modifier = Modifier.testTag(TestTags.CATEGORY_DETAIL_RETRY_BUTTON)
        ) {
            Text(text = stringResource(R.string.common_retry))
        }
    }
}

@Composable
private fun EmptyCategoryContainer(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .testTag(TestTags.CATEGORY_DETAIL_EMPTY_STATE)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.category_detail_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.category_detail_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun PaginatedCategory(
    pagingState: LazyPagingItems<Movie>,
    onNavigateToMovieDetail: (Movie) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    val titleColor = MaterialTheme.colorScheme.onBackground
    PrefetchLazyGridImages(
        gridState = gridState,
        itemCount = pagingState.itemCount,
        imageUrlAt = { idx ->
            pagingState.peek(idx)?.posterPath?.let(::getFullPosterPath).orEmpty()
        }
    )

    LazyVerticalGrid(
        state = gridState,
        modifier = modifier.testTag(TestTags.CATEGORY_DETAIL_GRID),
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(
            count = pagingState.itemCount,
            key = { idx -> pagingState.peek(idx)?.let { "${it.id}_$idx" } ?: "placeholder_$idx" },
            contentType = { "movie_poster" }
        ) { idx ->
            pagingState[idx]?.let {
                MovieItem(
                    movie = it,
                    titleColor = titleColor,
                    onNavigateToMovieDetail = onNavigateToMovieDetail
                )
            }
        }

        when (pagingState.loadState.append) {
            is LoadState.Loading -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .wrapContentWidth(Alignment.CenterHorizontally)
                    )
                }
            }

            is LoadState.Error -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.category_detail_load_more_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { pagingState.retry() },
                            modifier = Modifier.testTag(TestTags.CATEGORY_DETAIL_RETRY_BUTTON)
                        ) {
                            Text(
                                text = stringResource(R.string.common_retry),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            else -> Unit
        }
    }
}

@Preview(showBackground = true)
@Composable
fun CategoryDetailScreenLightPreview() {
    AVMovieTheme(darkTheme = false) {
        val pagingItems = flowOf(PagingData.from(MODEL_POPULAR_MOVIES)).collectAsLazyPagingItems()
        CategoryDetailScreen(
            pagingState = pagingItems,
            title = "Action",
            onNavigatingUp = {},
            onNavigateToMovieDetail = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun CategoryDetailScreenDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        val pagingItems = flowOf(PagingData.from(MODEL_POPULAR_MOVIES)).collectAsLazyPagingItems()
        CategoryDetailScreen(
            pagingState = pagingItems,
            title = "Action",
            onNavigatingUp = {},
            onNavigateToMovieDetail = {}
        )
    }
}