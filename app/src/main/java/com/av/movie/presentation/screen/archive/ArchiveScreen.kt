package com.av.movie.presentation.screen.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.av.avmovie.R
import com.av.movie.core.utils.getFullPosterPath
import com.av.movie.domain.model.Movie
import com.av.movie.dataTest.MODEL_POPULAR_MOVIES
import com.av.movie.presentation.components.GradientIcon
import com.av.movie.presentation.components.MovieItem
import com.av.movie.presentation.components.PrefetchLazyGridImages
import com.av.movie.ui.theme.AVMovieTheme

@Composable
fun ArchiveScreen(
    onNavigateToDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        MainContent(
            onNavigateToDownload = onNavigateToDownload,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun MainContent(
    onNavigateToDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    //TODO: make the whole layout scrollable, not just History list
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
    ) {
        ArchiveCategory(
            onNavigateToDownload = onNavigateToDownload,
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 12.dp)
        )
        WatchHistory(
            modifier = Modifier
                .weight(99f)
                .fillMaxWidth()
                .padding(top = 12.dp, start = 8.dp, end = 8.dp)
        )
    }
}

@Composable
fun ArchiveCategory(
    onNavigateToDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
    ) {
        ArchiveItem(
            icon = ImageVector.vectorResource(R.drawable.ic_download),
            title = stringResource(R.string.archive_downloads),
            onClick = onNavigateToDownload,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        ArchiveItem(
            icon = ImageVector.vectorResource(R.drawable.ic_archive),
            title = stringResource(R.string.archive_favorite_movies),
            onClick = {},
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun ArchiveItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp)
            )
            .background(color = MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
            .padding(vertical = 16.dp, horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GradientIcon(
                icon = icon,
                modifier = Modifier
                    .size(24.dp),
                contentDescription = ""
            )
            Text(
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                ),
                text = title,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .weight(99f)
            )
            GradientIcon(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "",
                modifier = Modifier
                    .size(24.dp)
            )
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

@Preview
@Composable
fun ArchiveScreenPreview() {
    AVMovieTheme(darkTheme = true) {
        ArchiveScreen(
            onNavigateToDownload = {}
        )
    }
}

@Preview
@Composable
fun ArchiveItemPreview() {
    ArchiveItem(
        icon = ImageVector.vectorResource(R.drawable.ic_launcher_background),
        title = "Download",
        onClick = {}
    )
}