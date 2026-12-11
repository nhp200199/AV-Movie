package com.av.movie.presentation.screen.archive

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.av.avmovie.R
import com.av.movie.core.utils.getFullBackdropPath
import com.av.movie.core.utils.getFullPosterPath
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.SavedMovie
import com.av.movie.domain.model.WatchProgress
import com.av.movie.presentation.components.MovieItem
import com.av.movie.presentation.components.PrefetchLazyGridImages
import com.av.movie.presentation.components.PrefetchLazyListImages
import com.av.movie.presentation.components.rememberThumbnailImageRequest
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.White

@Composable
fun ArchiveScreenVM(
    onNavigateToContinueWatching: (WatchProgress) -> Unit = {},
    onNavigateToMovieDetail: (Movie) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ArchiveViewModel = hiltViewModel()
) {
    val continueWatchingItems by viewModel.continueWatching.collectAsStateWithLifecycle()
    val savedMovies by viewModel.savedMovies.collectAsStateWithLifecycle()
    val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()
    ArchiveScreen(
        continueWatchingItems = continueWatchingItems,
        savedMovies = savedMovies,
        currentLanguage = currentLanguage,
        onNavigateToContinueWatching = onNavigateToContinueWatching,
        onNavigateToMovieDetail = onNavigateToMovieDetail,
        onUnsaveMovie = viewModel::unsaveMovie,
        modifier = modifier
    )
}

@Composable
fun ArchiveScreen(
    continueWatchingItems: List<WatchProgress> = emptyList(),
    savedMovies: List<SavedMovie> = emptyList(),
    currentLanguage: AppLanguage = AppLanguage.DEFAULT,
    onNavigateToContinueWatching: (WatchProgress) -> Unit = {},
    onNavigateToMovieDetail: (Movie) -> Unit = {},
    onUnsaveMovie: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var pendingUnsaveMovie by remember { mutableStateOf<SavedMovie?>(null) }

    Box(
        modifier = modifier
            .testTag(TestTags.ARCHIVE_SCREEN)
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ArchiveContentGrid(
            continueWatchingItems = continueWatchingItems,
            savedMovies = savedMovies,
            currentLanguage = currentLanguage,
            onNavigateToContinueWatching = onNavigateToContinueWatching,
            onNavigateToMovieDetail = onNavigateToMovieDetail,
            onSavedMovieLongClick = { savedMovie -> pendingUnsaveMovie = savedMovie },
            modifier = Modifier.fillMaxSize()
        )

        pendingUnsaveMovie?.let { movieToUnsave ->
            UnsaveMovieBottomSheet(
                movie = movieToUnsave,
                onConfirmUnsave = {
                    onUnsaveMovie(movieToUnsave.movieId)
                    pendingUnsaveMovie = null
                },
                onDismiss = { pendingUnsaveMovie = null }
            )
        }
    }
}

@Composable
private fun ArchiveContentGrid(
    continueWatchingItems: List<WatchProgress>,
    savedMovies: List<SavedMovie>,
    currentLanguage: AppLanguage,
    onNavigateToContinueWatching: (WatchProgress) -> Unit,
    onNavigateToMovieDetail: (Movie) -> Unit,
    onSavedMovieLongClick: (SavedMovie) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    val headerCount = (if (continueWatchingItems.isNotEmpty()) 1 else 0) + 1

    if (savedMovies.isNotEmpty()) {
        PrefetchLazyGridImages(
            gridState = gridState,
            itemCount = headerCount + savedMovies.size,
            imageUrlAt = { gridIdx ->
                val movieIdx = gridIdx - headerCount
                if (movieIdx in savedMovies.indices) {
                    getFullPosterPath(savedMovies[movieIdx].posterPath)
                } else {
                    ""
                }
            }
        )
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(2),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        modifier = modifier.testTag(TestTags.ARCHIVE_SAVED_GRID)
    ) {
        if (continueWatchingItems.isNotEmpty()) {
            item(
                key = "continue_watching",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "continue_watching_section"
            ) {
                ContinueWatchingSection(
                    items = continueWatchingItems,
                    currentLanguage = currentLanguage,
                    onItemClick = onNavigateToContinueWatching
                )
            }
        }

        item(
            key = "saved_header",
            span = { GridItemSpan(maxLineSpan) },
            contentType = "saved_header"
        ) {
            Text(
                text = stringResource(R.string.archive_saved_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .testTag(TestTags.ARCHIVE_SAVED_TITLE)
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp)
            )
        }

        if (savedMovies.isEmpty()) {
            item(
                key = "saved_empty",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "saved_empty"
            ) {
                SavedMoviesEmptyState(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 48.dp)
                )
            }
        } else {
            items(
                count = savedMovies.size,
                key = { savedMovies[it].movieId },
                contentType = { "saved_movie_poster" }
            ) { idx ->
                val savedMovie = savedMovies[idx]
                val itemPadding = if (idx % 2 == 0) {
                    PaddingValues(start = 16.dp, end = 8.dp)
                } else {
                    PaddingValues(start = 8.dp, end = 16.dp)
                }
                MovieItem(
                    movie = savedMovie.toMovie(),
                    titleColor = MaterialTheme.colorScheme.onBackground,
                    onNavigateToMovieDetail = onNavigateToMovieDetail,
                    onLongClick = { onSavedMovieLongClick(savedMovie) },
                    modifier = Modifier.padding(itemPadding)
                )
            }
        }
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
private fun SavedMoviesEmptyState(
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.testTag(TestTags.ARCHIVE_SAVED_EMPTY_STATE)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_bookmark_outline),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.archive_saved_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.archive_saved_empty_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnsaveMovieBottomSheet(
    movie: SavedMovie,
    onConfirmUnsave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.testTag(TestTags.ARCHIVE_UNSAVE_SHEET)
    ) {
        UnsaveMovieSheetContent(
            movie = movie,
            onConfirmUnsave = onConfirmUnsave,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun UnsaveMovieSheetContent(
    movie: SavedMovie,
    onConfirmUnsave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val posterPlaceholder = painterResource(id = R.drawable.placeholder_movie_poster)
    val posterRequest = rememberThumbnailImageRequest(getFullPosterPath(movie.posterPath))
    val releaseYear = movie.releaseDate.take(4).takeIf { it.length == 4 }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = stringResource(R.string.archive_unsave_title),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 14.dp)
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AsyncImage(
                model = posterRequest,
                contentDescription = movie.title,
                placeholder = posterPlaceholder,
                error = posterPlaceholder,
                fallback = posterPlaceholder,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(60.dp)
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(10.dp))
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = movie.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (releaseYear != null) {
                    Text(
                        text = releaseYear,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = stringResource(R.string.archive_unsave_message),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier
                    .testTag(TestTags.ARCHIVE_UNSAVE_CANCEL_BUTTON)
                    .weight(1f)
                    .height(46.dp)
            ) {
                Text(
                    text = stringResource(R.string.common_cancel),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = onConfirmUnsave,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = White
                ),
                modifier = Modifier
                    .testTag(TestTags.ARCHIVE_UNSAVE_CONFIRM_BUTTON)
                    .weight(1f)
                    .height(46.dp)
            ) {
                Text(
                    text = stringResource(R.string.archive_unsave_confirm),
                    fontWeight = FontWeight.Bold
                )
            }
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

private val SAMPLE_SAVED_MOVIES = listOf(
    SavedMovie(
        movieId = 558449,
        title = "Gladiator II",
        posterPath = "/2cxhvwyEwRlysAmRH4iodkvo0z5.jpg",
        backdropPath = "/euYIwmwkmz95mnXvufEmbL6ovhZ.jpg",
        voteAverage = 6.8,
        releaseDate = "2024-11-13",
        savedAtMillis = 3_000L
    ),
    SavedMovie(
        movieId = 533535,
        title = "Deadpool & Wolverine",
        posterPath = "/8cdWjvZQUExUUTzyp4t6EDMubfO.jpg",
        backdropPath = "/yDHYTfA3R0jFYba16jBB1ef8oIt.jpg",
        voteAverage = 7.7,
        releaseDate = "2024-07-24",
        savedAtMillis = 2_000L
    )
)

@Preview(showBackground = true)
@Composable
fun ArchiveScreenDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        ArchiveScreen(
            continueWatchingItems = SAMPLE_CONTINUE_WATCHING,
            savedMovies = SAMPLE_SAVED_MOVIES
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ArchiveScreenLightPreview() {
    AVMovieTheme(darkTheme = false) {
        ArchiveScreen(
            continueWatchingItems = SAMPLE_CONTINUE_WATCHING,
            savedMovies = SAMPLE_SAVED_MOVIES
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ArchiveScreenEmptyPreview() {
    AVMovieTheme(darkTheme = true) {
        ArchiveScreen(
            continueWatchingItems = emptyList(),
            savedMovies = emptyList()
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun UnsaveMovieSheetLightPreview() {
    AVMovieTheme(darkTheme = false) {
        UnsaveMovieSheetContent(
            movie = SAMPLE_SAVED_MOVIES.first(),
            onConfirmUnsave = {},
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1F222A)
@Composable
private fun UnsaveMovieSheetDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        UnsaveMovieSheetContent(
            movie = SAMPLE_SAVED_MOVIES.first(),
            onConfirmUnsave = {},
            onDismiss = {}
        )
    }
}