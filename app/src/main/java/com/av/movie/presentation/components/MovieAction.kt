package com.av.movie.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.av.avmovie.R
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.LocalAVMovieColors
import com.av.movie.ui.theme.White

@Composable
fun MovieAction(
    isSaved: Boolean,
    modifier: Modifier = Modifier,
    isPlayEnabled: Boolean = true,
    playLabel: String = stringResource(R.string.movie_action_play),
    onPlayClick: () -> Unit = {},
    onSaveClick: () -> Unit = {}
) {
    val contentColor = MaterialTheme.colorScheme.onBackground
    val outlineColor = MaterialTheme.colorScheme.outline
    val accentColor = MaterialTheme.colorScheme.primary
    val accentGradient = LocalAVMovieColors.current.accentGradient

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Play button expands to fill remaining parent width (Option A)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .testTag(TestTags.MOVIE_ACTION_WATCH_NOW_BUTTON)
                .weight(1f)
                .height(44.dp)
                .alpha(if (isPlayEnabled) 1f else 0.45f)
                .clip(CircleShape)
                .background(brush = accentGradient)
                .clickable(enabled = isPlayEnabled, onClick = onPlayClick)
                .padding(horizontal = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(color = White, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = playLabel,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Compact Save pill button beside Play
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .testTag(TestTags.MOVIE_ACTION_FAVORITE_BUTTON)
                .height(44.dp)
                .clip(CircleShape)
                .background(
                    color = if (isSaved) accentColor.copy(alpha = 0.14f) else Color.Transparent
                )
                .border(
                    width = 1.5.dp,
                    color = if (isSaved) accentColor else outlineColor,
                    shape = CircleShape
                )
                .clickable(onClick = onSaveClick)
                .padding(horizontal = 18.dp)
        ) {
            val saveLabel = stringResource(
                if (isSaved) R.string.movie_action_saved else R.string.movie_action_save
            )
            Icon(
                painter = painterResource(
                    id = if (isSaved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark_outline
                ),
                contentDescription = saveLabel,
                tint = if (isSaved) accentColor else contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = saveLabel,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isSaved) accentColor else contentColor
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MovieActionPreview() {
    AVMovieTheme(darkTheme = true) {
        MovieAction(
            isSaved = false,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun MovieActionSavedLightPreview() {
    AVMovieTheme(darkTheme = false) {
        MovieAction(
            isSaved = true,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun MovieActionOpenYoutubePreview() {
    AVMovieTheme(darkTheme = true) {
        MovieAction(
            isSaved = false,
            playLabel = "Open Youtube",
            modifier = Modifier.padding(16.dp)
        )
    }
}