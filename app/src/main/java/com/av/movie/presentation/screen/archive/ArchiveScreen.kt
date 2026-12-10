package com.av.movie.presentation.screen.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.av.avmovie.R
import com.av.movie.core.utils.getFullBackdropPath
import com.av.movie.core.utils.getFullPosterPath
import com.av.movie.dataTest.MODEL_POPULAR_MOVIES
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.WatchProgress
import com.av.movie.presentation.components.MovieItem
import com.av.movie.presentation.components.PrefetchLazyGridImages
import com.av.movie.presentation.components.PrefetchLazyListImages
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme

@Composable
fun ArchiveScreenVM(
    onNavigateToContinueWatching: (WatchProgress) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ArchiveViewModel = hiltViewModel()
) {
    val continueWatchingItems by viewModel.continueWatching.collectAsStateWithLifecycle()
    val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()
    ArchiveScreen(
        continueWatchingItems = continueWatchingItems,
        currentLanguage = currentLanguage,
        onNavigateToContinueWatching = onNavigateToContinueWatching,
        modifier = modifier
    )
}

@Composable
fun ArchiveScreen(
    continueWatchingItems: List<WatchProgress> = emptyList(),
    currentLanguage: AppLanguage = AppLanguage.DEFAULT,
    onNavigateToContinueWatching: (WatchProgress) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .testTag(TestTags.ARCHIVE_SCREEN)
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        MainContent(
            continueWatchingItems = continueWatchingItems,
            currentLanguage = currentLanguage,
            onNavigateToContinueWatching = onNavigateToContinueWatching,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun MainContent(
    continueWatchingItems: List<WatchProgress>,
    currentLanguage: AppLanguage = AppLanguage.DEFAULT,
    onNavigateToContinueWatching: (WatchProgress) -> Unit,
    modifier: Modifier = Modifier
) {
    //TODO: make the whole layout scrollable, not just History list
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
    ) {
        if (continueWatchingItems.isNotEmpty()) {
            ContinueWatchingSection(
                items = continueWatchingItems,
                currentLanguage = currentLanguage,
                onItemClick = onNavigateToContinueWatching
            )
        }
        WatchHistory(
            modifier = Modifier
                .weight(99f)
                .fillMaxWidth()
                .padding(top = 16.dp, start = 16.dp, end = 16.dp)
        )
    }
}

@Composable
fun ContinueWatchingSection(
    items: List<WatchProgress>,
    onItemClick: (WatchProgress) -> Unit,
    modifier: Modifier = Modifier,
    currentLanguage: AppLanguage = AppLanguage.DEFAULT
) {
    val listState = rememberLazyListState()
    PrefetchLazyListImages(
        listState = listState,
        itemCount = items.size,
        imageUrlAt = { getFullBackdropPath(items[it].backdropPath) }
    )

    Column(
        modifier = modifier
            .testTag(TestTags.ARCHIVE_CONTINUE_WATCHING_SECTION)
            .fillMaxWidth()
            .padding(top = 16.dp)
    ) {
        Text(
            text = stringResource(R.string.archive_continue_watching),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .testTag(TestTags.ARCHIVE_CONTINUE_WATCHING_TITLE)
                .padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .testTag(TestTags.ARCHIVE_CONTINUE_WATCHING_LIST)
                .fillMaxWidth()
        ) {
            items(
                count = items.size,
                key = { items[it].movieId },
                contentType = { "continue_watching" }
            ) { idx ->
                val item = items[idx]
                ContinueWatchingItem(
                    item = item,
                    currentLanguage = currentLanguage,
                    onClick = { onItemClick(item) }
                )
            }
        }
    }
}

@Composable
fun WatchHistory(
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.archive_history),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.archive_history_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        History(
            movies = MODEL_POPULAR_MOVIES,
            onNavigateToMovieDetail = {}
        )
    }
}

@Composable
fun History(
    modifier: Modifier = Modifier,
    movies: List<Movie>,
    onNavigateToMovieDetail: (Movie) -> Unit
) {
    val gridState = rememberLazyGridState()
    PrefetchLazyGridImages(
        gridState = gridState,
        itemCount = movies.size,
        imageUrlAt = { getFullPosterPath(movies[it].posterPath) }
    )

    LazyVerticalGrid(
        state = gridState,
        modifier = modifier,
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {

        items(
            count = movies.size,
            key = { movies[it].id },
            contentType = { "movie_poster" }
        ) { idx ->
            MovieItem(
                movie = movies[idx],
                titleColor = MaterialTheme.colorScheme.onBackground,
                onNavigateToMovieDetail = onNavigateToMovieDetail
            )
        }
    }
}

private val SAMPLE_CONTINUE_WATCHING = listOf(
    WatchProgress(
        movieId = 558449,
        videoId = "_ZBYN01c7OM",
        movieTitle = "Gladiator II: Rise of Rome",
        backdropPath = "/euYIwmwkmz95mnXvufEmbL6ovhZ.jpg",
        positionSeconds = 180f,
        durationSeconds = 300f,
        lastWatchedAtMillis = 2_000L
    ),
    WatchProgress(
        movieId = 533535,
        videoId = "uwd0uX0h1Mc",
        movieTitle = "Deadpool & Wolverine Deep Dive Review",
        backdropPath = "/yDHYTfA3R0jFYba16jBB1ef8oIt.jpg",
        positionSeconds = 90f,
        durationSeconds = 360f,
        lastWatchedAtMillis = 1_000L
    )
)

@Preview(showBackground = true)
@Composable
fun ArchiveScreenDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        ArchiveScreen(
            continueWatchingItems = SAMPLE_CONTINUE_WATCHING
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ArchiveScreenLightPreview() {
    AVMovieTheme(darkTheme = false) {
        ArchiveScreen(
            continueWatchingItems = SAMPLE_CONTINUE_WATCHING
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ArchiveScreenEmptyPreview() {
    AVMovieTheme(darkTheme = true) {
        ArchiveScreen(
            continueWatchingItems = emptyList()
        )
    }
}
