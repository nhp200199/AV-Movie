package com.av.movie.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.av.movie.core.utils.getFullPosterPath
import com.av.movie.dataTest.GLADIATOR_II
import com.av.movie.domain.model.Movie
import com.av.movie.presentation.testing.TestTags

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MovieItem(
    movie: Movie,
    modifier: Modifier = Modifier,
    isBackdrop: Boolean = false,
    titleColor: Color = Color.White,
    onNavigateToMovieDetail: (Movie) -> Unit = {},
    onLongClick: ((Movie) -> Unit)? = null
) {
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            onClick = { onNavigateToMovieDetail(movie) },
            onLongClick = { onLongClick(movie) }
        )
    } else {
        Modifier.clickable { onNavigateToMovieDetail(movie) }
    }
    Column(
        modifier = modifier
            .testTag(TestTags.movieItem(movie.id))
            .then(clickModifier),
    ) {
        val placeholderRes = if (isBackdrop) {
            R.drawable.placeholder_movie_backdrop
        } else {
            R.drawable.placeholder_movie_poster
        }
        val imageUrl = if (isBackdrop) {
            getFullBackdropPath(movie.backdropPath)
        } else {
            getFullPosterPath(movie.posterPath)
        }
        val imageRequest = rememberThumbnailImageRequest(imageUrl)
        val placeholderPainter = painterResource(id = placeholderRes)
        Box {
            AsyncImage(
                model = imageRequest,
                placeholder = placeholderPainter,
                error = placeholderPainter,
                fallback = placeholderPainter,
                contentDescription = movie.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isBackdrop) 16f / 9f else 3f / 4f)
                    .clip(RoundedCornerShape(12.dp))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 8.dp, top = 8.dp)
            ) {
                RatingBadge(rating = movie.voteAverage)
            }
        }

        // Only show title for horizontal backdrop movie cards
        if (isBackdrop) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = movie.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MovieItemPreview() {
    MovieItem(movie = GLADIATOR_II, modifier = Modifier.width(148.dp))
}