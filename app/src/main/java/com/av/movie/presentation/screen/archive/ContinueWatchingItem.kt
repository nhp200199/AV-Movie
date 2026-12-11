package com.av.movie.presentation.screen.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.av.avmovie.R
import com.av.movie.core.utils.getFullBackdropPath
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.WatchProgress
import com.av.movie.presentation.components.rememberThumbnailImageRequest
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.LocalAVMovieColors

@Composable
fun ContinueWatchingItem(
    item: WatchProgress,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentLanguage: AppLanguage = AppLanguage.DEFAULT
) {
    val displayTitle = item.titleFor(currentLanguage)

    Column(
        modifier = modifier
            .testTag(TestTags.archiveContinueWatchingItem(item.movieId))
            .width(CONTINUE_WATCHING_CARD_WIDTH)
            .clickable(onClick = onClick)
    ) {
        val placeholderPainter = painterResource(id = R.drawable.placeholder_movie_backdrop)
        val imageRequest = rememberThumbnailImageRequest(getFullBackdropPath(item.backdropPath))

        AsyncImage(
            model = imageRequest,
            placeholder = placeholderPainter,
            error = placeholderPainter,
            fallback = placeholderPainter,
            contentDescription = displayTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
        )

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .testTag(TestTags.archiveContinueWatchingProgress(item.movieId))
                    .fillMaxHeight()
                    .fillMaxWidth(item.progressFraction)
                    .background(brush = LocalAVMovieColors.current.accentGradient)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = displayTitle,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val CONTINUE_WATCHING_CARD_WIDTH = 167.dp

@Preview(showBackground = true)
@Composable
private fun ContinueWatchingItemDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        ContinueWatchingItem(
            item = WatchProgress(
                movieId = 558449,
                videoId = "_ZBYN01c7OM",
                movieTitle = "Gladiator II: The Epic Sequel Review",
                backdropPath = "/euYIwmwkmz95mnXvufEmbL6ovhZ.jpg",
                positionSeconds = 180f,
                durationSeconds = 300f,
                lastWatchedAtMillis = 1_000L
            ),
            onClick = {},
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ContinueWatchingItemLightPreview() {
    AVMovieTheme(darkTheme = false) {
        ContinueWatchingItem(
            item = WatchProgress(
                movieId = 558449,
                videoId = "_ZBYN01c7OM",
                movieTitle = "Gladiator II: The Epic Sequel Review",
                backdropPath = "/euYIwmwkmz95mnXvufEmbL6ovhZ.jpg",
                positionSeconds = 180f,
                durationSeconds = 300f,
                lastWatchedAtMillis = 1_000L
            ),
            onClick = {},
            modifier = Modifier.padding(8.dp)
        )
    }
}