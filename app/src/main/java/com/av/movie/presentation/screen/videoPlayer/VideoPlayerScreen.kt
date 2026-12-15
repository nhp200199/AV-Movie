package com.av.movie.presentation.screen.videoPlayer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.av.avmovie.R
import com.av.movie.core.utils.openVideoOnYouTube
import com.av.movie.domain.analytics.AnalyticsScreenNames
import com.av.movie.domain.usecase.PlaybackState
import com.av.movie.presentation.analytics.TrackScreenView
import com.av.movie.presentation.navigation.VideoFallbackSource
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.DarkSurface
import com.av.movie.ui.theme.LocalAVMovieColors
import com.av.movie.ui.theme.White
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

@Composable
fun VideoPlayerScreenVM(
    videoId: String,
    title: String = "",
    subtitle: String = "",
    movieId: Int = -1,
    movieTitle: String = "",
    movieTitleEn: String = "",
    backdropPath: String = "",
    startSeconds: Float = 0f,
    trackProgress: Boolean = false,
    entrySource: String = "movie_detail",
    fallbackSources: List<VideoFallbackSource> = emptyList(),
    onActiveVideoChanged: (String) -> Unit = {},
    onBackClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: VideoPlayerViewModel = hiltViewModel()
) {
    TrackScreenView(AnalyticsScreenNames.VIDEO_PLAYER)

    LaunchedEffect(movieId, videoId, trackProgress, entrySource) {
        viewModel.initSession(
            movieId = movieId,
            videoId = videoId,
            title = title,
            subtitle = subtitle,
            movieTitle = movieTitle,
            movieTitleEn = movieTitleEn,
            backdropPath = backdropPath,
            routeStartSeconds = startSeconds,
            trackProgress = trackProgress,
            entrySource = entrySource,
            fallbackSources = fallbackSources
        )
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val effectiveVideoId = uiState.activeVideoId.ifBlank { videoId }
    val effectiveTitle = uiState.activeTitle.ifBlank { title }
    val effectiveSubtitle = uiState.activeSubtitle.ifBlank { subtitle }

    LaunchedEffect(uiState.activeVideoId) {
        if (uiState.activeVideoId.isNotBlank() && uiState.activeVideoId != videoId) {
            onActiveVideoChanged(uiState.activeVideoId)
        }
    }

    VideoPlayerScreen(
        videoId = effectiveVideoId,
        title = effectiveTitle,
        subtitle = effectiveSubtitle,
        isInitialPositionReady = uiState.isInitialPositionReady,
        initialStartSeconds = uiState.initialStartSeconds,
        hasNextLink = uiState.hasNextLink,
        linkRevision = uiState.linkRevision,
        onBackClick = onBackClick,
        onVideoDuration = viewModel::onVideoDuration,
        onCurrentSecond = viewModel::onCurrentSecond,
        onPlaybackStateChanged = viewModel::onPlaybackStateChanged,
        onPlayerError = { error -> viewModel.onPlayerError(error.name) },
        onTryAnotherLink = viewModel::onTryAnotherLink,
        onPersistProgress = viewModel::persistProgress,
        modifier = modifier
    )
}

@Composable
fun VideoPlayerScreen(
    videoId: String,
    title: String = "",
    subtitle: String = "",
    onBackClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    isInitialPositionReady: Boolean = true,
    initialStartSeconds: Float = 0f,
    hasNextLink: Boolean = false,
    linkRevision: Int = 0,
    onVideoDuration: (Float) -> Unit = {},
    onCurrentSecond: (Float) -> Unit = {},
    onPlaybackStateChanged: (PlaybackState) -> Unit = {},
    onPlayerError: (PlayerConstants.PlayerError) -> Unit = {},
    onTryAnotherLink: () -> Unit = {},
    onPersistProgress: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isInspection = LocalInspectionMode.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnPersistProgress by rememberUpdatedState(onPersistProgress)

    if (!isInspection) {
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    currentOnPersistProgress()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                currentOnPersistProgress()
            }
        }

        DisposableEffect(context, view) {
            val activity = context.findActivity()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            val insetsController = activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view)
            }
            insetsController?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())

            onDispose {
                insetsController?.show(WindowInsetsCompat.Type.systemBars())
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    var playerError by remember(videoId, linkRevision) { mutableStateOf<PlayerConstants.PlayerError?>(null) }
    var isPlayerReady by remember(videoId, linkRevision) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .testTag(TestTags.VIDEO_PLAYER_SCREEN)
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (isInspection) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF101218))
            ) {
                Text(
                    text = "YouTube Player ($videoId)",
                    color = White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        } else {
            if (isInitialPositionReady) {
                key(videoId, linkRevision) {
                    YouTubePlayerContainer(
                        videoId = videoId,
                        initialStartSeconds = initialStartSeconds,
                        onPlayerReady = {
                            isPlayerReady = true
                            playerError = null
                        },
                        onPlayerError = { error ->
                            playerError = error
                            onPlayerError(error)
                        },
                        onVideoDuration = onVideoDuration,
                        onCurrentSecond = onCurrentSecond,
                        onPlaybackStateChanged = onPlaybackStateChanged
                    )
                }
            }

            if ((!isInitialPositionReady || !isPlayerReady) && playerError == null) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .testTag(TestTags.VIDEO_PLAYER_BACK_BUTTON)
                .align(Alignment.TopStart)
                .displayCutoutPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                tint = White
            )
        }

        val currentError = playerError
        if (currentError != null) {
            VideoPlayerErrorOverlay(
                error = currentError,
                hasNextLink = hasNextLink,
                canOpenInYouTube = videoId.isNotBlank(),
                onTryAnotherLink = {
                    playerError = null
                    isPlayerReady = false
                    onTryAnotherLink()
                },
                onOpenYouTube = {
                    openVideoOnYouTube(context, videoId)
                },
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun YouTubePlayerContainer(
    videoId: String,
    initialStartSeconds: Float,
    onPlayerReady: (YouTubePlayer) -> Unit,
    onPlayerError: (PlayerConstants.PlayerError) -> Unit,
    onVideoDuration: (Float) -> Unit,
    onCurrentSecond: (Float) -> Unit,
    onPlaybackStateChanged: (PlaybackState) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentVideoId by rememberUpdatedState(videoId)
    val currentStartSeconds by rememberUpdatedState(initialStartSeconds)
    val currentOnReady by rememberUpdatedState(onPlayerReady)
    val currentOnError by rememberUpdatedState(onPlayerError)
    val currentOnVideoDuration by rememberUpdatedState(onVideoDuration)
    val currentOnCurrentSecond by rememberUpdatedState(onCurrentSecond)
    val currentOnPlaybackStateChanged by rememberUpdatedState(onPlaybackStateChanged)

    val playerView = remember(context) {
        YouTubePlayerView(context).apply {
            enableAutomaticInitialization = false
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            matchParent()
        }
    }

    DisposableEffect(lifecycleOwner, playerView) {
        val listener = object : AbstractYouTubePlayerListener() {
            override fun onReady(youTubePlayer: YouTubePlayer) {
                currentOnReady(youTubePlayer)
                if (currentVideoId.isNotBlank()) {
                    youTubePlayer.loadVideo(currentVideoId, currentStartSeconds)
                } else {
                    currentOnError(PlayerConstants.PlayerError.INVALID_PARAMETER_IN_REQUEST)
                }
            }

            override fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float) {
                currentOnVideoDuration(duration)
            }

            override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                currentOnCurrentSecond(second)
            }

            override fun onStateChange(
                youTubePlayer: YouTubePlayer,
                state: PlayerConstants.PlayerState
            ) {
                currentOnPlaybackStateChanged(state.toPlaybackState())
            }

            override fun onError(
                youTubePlayer: YouTubePlayer,
                error: PlayerConstants.PlayerError
            ) {
                currentOnError(error)
            }
        }

        val options = IFramePlayerOptions.Builder()
            .controls(1)
            .fullscreen(0)
            .rel(0)
            .origin("https://${context.packageName}")
            .build()

        lifecycleOwner.lifecycle.addObserver(playerView)
        playerView.initialize(listener, true, options)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(playerView)
            playerView.release()
        }
    }

    AndroidView(
        factory = { playerView },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun VideoPlayerErrorOverlay(
    error: PlayerConstants.PlayerError,
    hasNextLink: Boolean,
    canOpenInYouTube: Boolean,
    onTryAnotherLink: () -> Unit,
    onOpenYouTube: () -> Unit,
    modifier: Modifier = Modifier
) {
    val errorDescription = when (error) {
        PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ->
            stringResource(R.string.video_player_error_not_embeddable)

        PlayerConstants.PlayerError.VIDEO_NOT_FOUND ->
            stringResource(R.string.video_player_error_not_found)

        PlayerConstants.PlayerError.INVALID_PARAMETER_IN_REQUEST ->
            stringResource(R.string.video_player_error_invalid_link)

        else ->
            stringResource(R.string.video_player_error_generic)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .padding(24.dp)
            .widthIn(max = 420.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(DarkSurface.copy(alpha = 0.94f))
            .border(1.dp, White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(20.dp)
    ) {
        Text(
            text = stringResource(R.string.video_player_error_title),
            color = White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = errorDescription,
            color = White.copy(alpha = 0.8f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasNextLink) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .testTag(TestTags.VIDEO_PLAYER_RETRY_BUTTON)
                        .clip(CircleShape)
                        .background(LocalAVMovieColors.current.accentGradient)
                        .clickable(onClick = onTryAnotherLink)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.video_player_try_another_link),
                        color = White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (canOpenInYouTube) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .testTag(TestTags.VIDEO_PLAYER_OPEN_YOUTUBE_BUTTON)
                        .clip(CircleShape)
                        .border(1.dp, White.copy(alpha = 0.35f), CircleShape)
                        .clickable(onClick = onOpenYouTube)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.video_player_open_youtube),
                        color = White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun PlayerConstants.PlayerState.toPlaybackState(): PlaybackState = when (this) {
    PlayerConstants.PlayerState.UNSTARTED -> PlaybackState.UNSTARTED
    PlayerConstants.PlayerState.ENDED -> PlaybackState.ENDED
    PlayerConstants.PlayerState.PLAYING -> PlaybackState.PLAYING
    PlayerConstants.PlayerState.PAUSED -> PlaybackState.PAUSED
    PlayerConstants.PlayerState.BUFFERING -> PlaybackState.BUFFERING
    PlayerConstants.PlayerState.VIDEO_CUED -> PlaybackState.VIDEO_CUED
    PlayerConstants.PlayerState.UNKNOWN -> PlaybackState.UNKNOWN
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(
    showBackground = true,
    widthDp = 720,
    heightDp = 360
)
@Composable
private fun VideoPlayerScreenPreview() {
    AVMovieTheme(darkTheme = true) {
        VideoPlayerScreen(
            videoId = "_ZBYN01c7OM",
            title = "Review Gladiator II: Phân tích cốt truyện & Điểm sáng",
            subtitle = "Phê Phim"
        )
    }
}

@Preview(
    showBackground = true,
    widthDp = 720,
    heightDp = 360
)
@Composable
private fun VideoPlayerErrorOverlayPreview() {
    AVMovieTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            VideoPlayerErrorOverlay(
                error = PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER,
                hasNextLink = true,
                canOpenInYouTube = true,
                onTryAnotherLink = {},
                onOpenYouTube = {},
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}