package com.av.movie.presentation.screen.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.av.avmovie.R
import com.av.movie.core.utils.getFullBackdropPath
import com.av.movie.domain.model.Movie
import com.av.movie.presentation.components.PrefetchLazyListImages
import com.av.movie.presentation.components.rememberThumbnailImageRequest
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.BrandPrimary

@Composable
fun ExploreScreenVM(
    vm: ExploreViewModel,
    onNavigateToMovieDetail: (Movie) -> Unit,
    onNavigateToSearchScreen: () -> Unit = {}
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPaused by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> hasPaused = true
                Lifecycle.Event.ON_RESUME -> {
                    if (hasPaused) {
                        hasPaused = false
                        vm.refreshIfNeeded()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    ExploreScreen(
        uiState = uiState,
        onNavigateToMovieDetail = onNavigateToMovieDetail,
        onNavigateToSearchScreen = onNavigateToSearchScreen
    )
}

@Composable
fun ExploreScreen(
    uiState: ExploreUiState,
    onNavigateToMovieDetail: (Movie) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToSearchScreen: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .testTag(TestTags.EXPLORE_SCREEN)
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ExploreSearchBar(
            onSearchClick = onNavigateToSearchScreen,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )

        when (uiState) {
            ExploreUiState.Hidden -> Unit

            ExploreUiState.Loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    CircularProgressIndicator(color = BrandPrimary)
                }
            }

            is ExploreUiState.Content -> {
                SearchedMoviesSection(
                    movies = uiState.movies,
                    onMovieClick = onNavigateToMovieDetail,
                    modifier = Modifier
                        .testTag(TestTags.EXPLORE_SEARCHED_MOVIES_SECTION)
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ExploreSearchBar(
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .testTag(TestTags.EXPLORE_SEARCH_BAR)
            .height(48.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onSearchClick)
            .padding(horizontal = 14.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = stringResource(R.string.explore_search_cd),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = stringResource(R.string.explore_search_placeholder),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SearchedMoviesSection(
    movies: List<Movie>,
    onMovieClick: (Movie) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    PrefetchLazyListImages(
        listState = listState,
        itemCount = movies.size,
        imageUrlAt = { getFullBackdropPath(movies[it].backdropPath) }
    )

    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.explore_searched_movies_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .testTag(TestTags.EXPLORE_SEARCHED_MOVIES_TITLE)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .testTag(TestTags.EXPLORE_SEARCHED_MOVIES_LIST)
                .fillMaxSize()
        ) {
            items(
                items = movies,
                key = { it.id },
                contentType = { "searched_movie_row" }
            ) { movie ->
                SearchedMovieRowItem(
                    movie = movie,
                    onClick = { onMovieClick(movie) }
                )
            }
        }
    }
}

@Composable
private fun SearchedMovieRowItem(
    movie: Movie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val imageUrl = getFullBackdropPath(movie.backdropPath)
    val imageRequest = rememberThumbnailImageRequest(imageUrl)
    val placeholderPainter = painterResource(id = R.drawable.placeholder_movie_backdrop)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .testTag(TestTags.exploreSearchedMovieItem(movie.id))
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = imageRequest,
            placeholder = placeholderPainter,
            error = placeholderPainter,
            fallback = placeholderPainter,
            contentDescription = movie.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(152.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
        )

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = movie.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 22.sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun previewSampleMovies(): List<Movie> = listOf(
    Movie(
        adult = false,
        backdropPath = "/backdrop_1.jpg",
        genreIds = listOf(28, 12),
        id = 1,
        originalLanguage = "en",
        originalTitle = "Avatar: The Way of Water",
        overview = "",
        popularity = 100.0,
        posterPath = "",
        releaseDate = "2022-12-14",
        title = "Avatar: The Way of Water",
        video = false,
        voteAverage = 7.7,
        voteCount = 12000
    ),
    Movie(
        adult = false,
        backdropPath = "/backdrop_2.jpg",
        genreIds = listOf(18, 878),
        id = 2,
        originalLanguage = "en",
        originalTitle = "Spider-Man: Across the Spider-Verse",
        overview = "",
        popularity = 95.0,
        posterPath = "",
        releaseDate = "2023-05-31",
        title = "Spider-Man: Across the Spider-Verse",
        video = false,
        voteAverage = 8.4,
        voteCount = 9000
    )
)

@Preview(showBackground = true)
@Composable
private fun ExploreScreenLightPreview() {
    AVMovieTheme(darkTheme = false) {
        ExploreScreen(
            uiState = ExploreUiState.Content(previewSampleMovies()),
            onNavigateToMovieDetail = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ExploreScreenDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        ExploreScreen(
            uiState = ExploreUiState.Content(previewSampleMovies()),
            onNavigateToMovieDetail = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ExploreScreenEmptyDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        ExploreScreen(
            uiState = ExploreUiState.Hidden,
            onNavigateToMovieDetail = {}
        )
    }
}
