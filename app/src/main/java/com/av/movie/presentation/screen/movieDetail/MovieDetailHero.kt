package com.av.movie.presentation.screen.movieDetail

import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.toBitmap
import com.av.avmovie.R
import com.av.movie.core.utils.extractYouTubeVideoId
import com.av.movie.core.utils.getFullPosterPath
import com.av.movie.core.utils.getYouTubeThumbnailUrl
import com.av.movie.domain.model.ReviewSource
import com.av.movie.presentation.components.rememberHeroImageRequest
import com.av.movie.presentation.components.rememberThumbnailImageRequest
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.Grey10
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val HERO_CROSSFADE_DURATION_MS = 200
private const val HERO_CACHE_MAX_ENTRIES = 8
private const val LETTERBOX_PROXY_MAX_SIDE_PX = 160
private const val BLUR_TARGET_MAX_SIDE_PX = 48
private const val BLUR_RADIUS_PX = 6
private const val NEAR_BLACK_CHANNEL_THRESHOLD = 26
private const val MAX_TRIM_RATIO = 0.55f
private const val FALLBACK_DARK_ARGB = 0xFF181A20.toInt()

internal enum class HeroDisplayMode {
    PLACEHOLDER_NO_SCRIM,
    POSTER_WITH_SCRIM,
    YOUTUBE_THUMBNAIL_WITH_BLUR
}

internal data class LetterboxInsets(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

internal data class HeroEdgeColors(
    val topArgb: Int,
    val middleArgb: Int,
    val bottomArgb: Int
)

private data class ProcessedYouTubeHero(
    val trimmedBitmap: ImageBitmap,
    val blurredBitmap: ImageBitmap,
    val edgeColors: HeroEdgeColors
)

private object HeroVisualCache {
    val entries = LruCache<String, ProcessedYouTubeHero>(HERO_CACHE_MAX_ENTRIES)
}

internal fun resolveHeroDisplayMode(
    hasSelectedReview: Boolean,
    isYouTubeThumbnailReady: Boolean,
    isPosterLoaded: Boolean
): HeroDisplayMode = when {
    hasSelectedReview && isYouTubeThumbnailReady -> HeroDisplayMode.YOUTUBE_THUMBNAIL_WITH_BLUR
    isPosterLoaded -> HeroDisplayMode.POSTER_WITH_SCRIM
    else -> HeroDisplayMode.PLACEHOLDER_NO_SCRIM
}

internal fun resolvePosterHeroUrl(posterPath: String, backdropPath: String): String {
    val fallbackPath = posterPath.ifBlank { backdropPath }.trim()
    return if (fallbackPath.isEmpty()) "" else getFullPosterPath(fallbackPath)
}

internal fun resolveYouTubeHeroUrl(selectedReview: ReviewSource?): String {
    if (selectedReview == null) return ""
    val explicitThumbnail = selectedReview.thumbnailUrl.trim()
    if (explicitThumbnail.isNotEmpty()) return explicitThumbnail
    val videoId = selectedReview.videoId.trim()
        .ifEmpty { extractYouTubeVideoId(selectedReview.youtubeUrl).orEmpty() }
    return if (videoId.isEmpty()) "" else getYouTubeThumbnailUrl(videoId)
}

/**
 * Renders the movie detail hero with a two-stage loading state machine:
 * 1. Placeholder (without scrim) while neither poster nor YouTube thumbnail is loaded.
 * 2. Movie poster (with top/bottom scrim) once loaded and while no YouTube thumbnail is ready.
 * 3. Letterbox-trimmed YouTube thumbnail fitted inside the hero over a thumbnail-colored blur layer.
 */
@Composable
fun MovieDetailHero(
    movieTitle: String,
    posterPath: String,
    backdropPath: String,
    selectedReview: ReviewSource?,
    modifier: Modifier = Modifier
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val posterUrl = remember(posterPath, backdropPath) {
        resolvePosterHeroUrl(posterPath = posterPath, backdropPath = backdropPath)
    }
    val youtubeUrl = remember(selectedReview) {
        resolveYouTubeHeroUrl(selectedReview)
    }

    val isInspection = LocalInspectionMode.current
    val posterPainter = rememberAsyncImagePainter(model = rememberThumbnailImageRequest(posterUrl))
    val posterState by posterPainter.state.collectAsState()

    val youtubePainter = rememberAsyncImagePainter(model = rememberHeroImageRequest(youtubeUrl))
    val youtubeState by youtubePainter.state.collectAsState()

    var processedYouTube by remember(youtubeUrl) {
        mutableStateOf(
            if (youtubeUrl.isNotEmpty()) HeroVisualCache.entries.get(youtubeUrl) else null
        )
    }
    var lastProcessedYouTube by remember { mutableStateOf(processedYouTube) }
    if (processedYouTube != null) {
        lastProcessedYouTube = processedYouTube
    }

    val successYouTubeImage = (youtubeState as? AsyncImagePainter.State.Success)?.result?.image
    LaunchedEffect(youtubeUrl, successYouTubeImage, isInspection) {
        if (isInspection || youtubeUrl.isEmpty() || successYouTubeImage == null) {
            if (youtubeUrl.isEmpty()) processedYouTube = null
            return@LaunchedEffect
        }
        val cached = HeroVisualCache.entries.get(youtubeUrl)
        if (cached != null) {
            processedYouTube = cached
            return@LaunchedEffect
        }
        val computed = withContext(Dispatchers.Default) {
            val softwareBitmap = successYouTubeImage
                .toBitmap(successYouTubeImage.width, successYouTubeImage.height, Bitmap.Config.ARGB_8888)
                .ensureSoftwareArgb8888()
            buildProcessedYouTubeHero(softwareBitmap)
        }
        HeroVisualCache.entries.put(youtubeUrl, computed)
        processedYouTube = computed
    }

    val displayMode = resolveHeroDisplayMode(
        hasSelectedReview = youtubeUrl.isNotEmpty(),
        isYouTubeThumbnailReady = processedYouTube != null,
        isPosterLoaded = posterState is AsyncImagePainter.State.Success
    )

    Box(
        modifier = modifier
            .testTag(TestTags.MOVIE_DETAIL_POSTER)
            .background(backgroundColor)
    ) {
        Crossfade(
            targetState = displayMode,
            animationSpec = tween(durationMillis = HERO_CROSSFADE_DURATION_MS),
            label = "movieDetailHeroDisplayMode"
        ) { mode ->
            when (mode) {
                HeroDisplayMode.PLACEHOLDER_NO_SCRIM -> {
                    Image(
                        painter = painterResource(id = R.drawable.placeholder_movie_poster),
                        contentDescription = movieTitle,
                        alignment = Alignment.TopCenter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                HeroDisplayMode.POSTER_WITH_SCRIM -> {
                    Image(
                        painter = posterPainter,
                        contentDescription = movieTitle,
                        alignment = Alignment.TopCenter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .drawPosterScrim(backgroundColor = backgroundColor)
                    )
                }

                HeroDisplayMode.YOUTUBE_THUMBNAIL_WITH_BLUR -> {
                    val heroVisual = processedYouTube ?: lastProcessedYouTube
                    if (heroVisual != null) {
                        YouTubeHeroContent(
                            movieTitle = movieTitle,
                            visual = heroVisual,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeHeroContent(
    movieTitle: String,
    visual: ProcessedYouTubeHero,
    modifier: Modifier = Modifier
) {
    val topColor by animateColorAsState(
        targetValue = Color(visual.edgeColors.topArgb),
        animationSpec = tween(durationMillis = HERO_CROSSFADE_DURATION_MS),
        label = "heroTopBlurColor"
    )
    val middleColor by animateColorAsState(
        targetValue = Color(visual.edgeColors.middleArgb),
        animationSpec = tween(durationMillis = HERO_CROSSFADE_DURATION_MS),
        label = "heroMiddleBlurColor"
    )
    val bottomColor by animateColorAsState(
        targetValue = Color(visual.edgeColors.bottomArgb),
        animationSpec = tween(durationMillis = HERO_CROSSFADE_DURATION_MS),
        label = "heroBottomBlurColor"
    )

    Box(modifier = modifier) {
        Image(
            bitmap = visual.blurredBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High,
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val colorTint = Brush.verticalGradient(
                        colors = listOf(
                            topColor.copy(alpha = 0.36f),
                            middleColor.copy(alpha = 0.24f),
                            bottomColor.copy(alpha = 0.36f)
                        )
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(colorTint)
                    }
                }
        )

        Image(
            bitmap = visual.trimmedBitmap,
            contentDescription = movieTitle,
            alignment = Alignment.Center,
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.High,
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun Modifier.drawPosterScrim(backgroundColor: Color): Modifier = drawWithCache {
    val topScrim = Brush.verticalGradient(
        colors = listOf(
            Grey10.copy(alpha = 0.55f),
            Color.Transparent
        ),
        startY = 0f,
        endY = size.height * 0.14f
    )
    val bottomScrim = Brush.verticalGradient(
        colors = listOf(
            Color.Transparent,
            backgroundColor.copy(alpha = 0.65f),
            backgroundColor
        ),
        startY = size.height * 0.79f,
        endY = size.height
    )
    onDrawWithContent {
        drawContent()
        drawRect(topScrim)
        drawRect(bottomScrim)
    }
}

private fun Bitmap.ensureSoftwareArgb8888(): Bitmap {
    val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        config == Bitmap.Config.HARDWARE
    return if (!isHardware && config == Bitmap.Config.ARGB_8888) {
        this
    } else {
        copy(Bitmap.Config.ARGB_8888, false)
    }
}

private fun buildProcessedYouTubeHero(source: Bitmap): ProcessedYouTubeHero {
    val trimmed = trimLetterboxBitmap(source)
    val (blurWidth, blurHeight) = computeScaledDimensions(
        width = trimmed.width,
        height = trimmed.height,
        maxSide = BLUR_TARGET_MAX_SIDE_PX,
        minSide = 4
    )
    val smallBitmap = if (trimmed.width == blurWidth && trimmed.height == blurHeight) {
        trimmed
    } else {
        Bitmap.createScaledBitmap(trimmed, blurWidth, blurHeight, true)
    }
    val smallPixels = IntArray(blurWidth * blurHeight)
    smallBitmap.getPixels(smallPixels, 0, blurWidth, 0, 0, blurWidth, blurHeight)

    val edgeColors = extractHeroEdgeColors(smallPixels, blurWidth, blurHeight)
    val blurredPixels = blurArgbPixels(smallPixels, blurWidth, blurHeight, radius = BLUR_RADIUS_PX)
    val blurredBitmap = Bitmap.createBitmap(blurWidth, blurHeight, Bitmap.Config.ARGB_8888).apply {
        setPixels(blurredPixels, 0, blurWidth, 0, 0, blurWidth, blurHeight)
    }

    return ProcessedYouTubeHero(
        trimmedBitmap = trimmed.asImageBitmap(),
        blurredBitmap = blurredBitmap.asImageBitmap(),
        edgeColors = edgeColors
    )
}

private fun trimLetterboxBitmap(source: Bitmap): Bitmap {
    val (proxyW, proxyH) = computeScaledDimensions(
        width = source.width,
        height = source.height,
        maxSide = LETTERBOX_PROXY_MAX_SIDE_PX,
        minSide = 4
    )
    val proxy = if (source.width == proxyW && source.height == proxyH) {
        source
    } else {
        Bitmap.createScaledBitmap(source, proxyW, proxyH, true)
    }
    val proxyPixels = IntArray(proxyW * proxyH)
    proxy.getPixels(proxyPixels, 0, proxyW, 0, 0, proxyW, proxyH)

    val proxyInsets = detectLetterboxInsets(proxyPixels, proxyW, proxyH)
    if (proxyInsets.left == 0 && proxyInsets.top == 0 &&
        proxyInsets.right == 0 && proxyInsets.bottom == 0
    ) {
        return source
    }

    val cropLeft = (proxyInsets.left * source.width.toFloat() / proxyW).roundToInt()
        .coerceIn(0, source.width - 1)
    val cropTop = (proxyInsets.top * source.height.toFloat() / proxyH).roundToInt()
        .coerceIn(0, source.height - 1)
    val cropRight = (proxyInsets.right * source.width.toFloat() / proxyW).roundToInt()
        .coerceIn(0, source.width - cropLeft - 1)
    val cropBottom = (proxyInsets.bottom * source.height.toFloat() / proxyH).roundToInt()
        .coerceIn(0, source.height - cropTop - 1)

    val targetW = source.width - cropLeft - cropRight
    val targetH = source.height - cropTop - cropBottom
    if (targetW < 4 || targetH < 4 || (cropLeft == 0 && cropTop == 0 && cropRight == 0 && cropBottom == 0)) {
        return source
    }

    return Bitmap.createBitmap(source, cropLeft, cropTop, targetW, targetH)
}

private fun computeScaledDimensions(
    width: Int,
    height: Int,
    maxSide: Int,
    minSide: Int
): Pair<Int, Int> {
    val safeW = max(1, width)
    val safeH = max(1, height)
    val longest = max(safeW, safeH)
    val scale = maxSide.toFloat() / longest.toFloat()
    val scaledW = (safeW * scale).roundToInt().coerceAtLeast(minSide)
    val scaledH = (safeH * scale).roundToInt().coerceAtLeast(minSide)
    return scaledW to scaledH
}

internal fun detectLetterboxInsets(
    pixels: IntArray,
    width: Int,
    height: Int
): LetterboxInsets {
    if (width < 4 || height < 4 || pixels.size < width * height) {
        return LetterboxInsets(0, 0, 0, 0)
    }

    var top = 0
    while (top < height && isHorizontalLineNearBlack(pixels, width, top, 0, width)) {
        top++
    }
    if (top >= height) {
        return LetterboxInsets(0, 0, 0, 0)
    }

    var bottom = 0
    while (bottom < height - top &&
        isHorizontalLineNearBlack(pixels, width, height - 1 - bottom, 0, width)
    ) {
        bottom++
    }

    if (top + bottom > (height * MAX_TRIM_RATIO) || height - top - bottom < 4) {
        top = 0
        bottom = 0
    }

    val yStart = top
    val yEnd = height - bottom
    var left = 0
    while (left < width && isVerticalLineNearBlack(pixels, width, left, yStart, yEnd)) {
        left++
    }
    if (left >= width) {
        return LetterboxInsets(0, 0, 0, 0)
    }

    var right = 0
    while (right < width - left &&
        isVerticalLineNearBlack(pixels, width, width - 1 - right, yStart, yEnd)
    ) {
        right++
    }

    if (left + right > (width * MAX_TRIM_RATIO) || width - left - right < 4) {
        left = 0
        right = 0
    }

    return LetterboxInsets(left = left, top = top, right = right, bottom = bottom)
}

private fun isHorizontalLineNearBlack(
    pixels: IntArray,
    width: Int,
    y: Int,
    xStart: Int,
    xEnd: Int
): Boolean {
    val span = xEnd - xStart
    if (span <= 0) return false
    val step = max(1, span / 16)
    val rowOffset = y * width
    var x = xStart
    while (x < xEnd) {
        if (!isNearBlackArgb(pixels[rowOffset + x])) return false
        x += step
    }
    return isNearBlackArgb(pixels[rowOffset + xEnd - 1])
}

private fun isVerticalLineNearBlack(
    pixels: IntArray,
    width: Int,
    x: Int,
    yStart: Int,
    yEnd: Int
): Boolean {
    val span = yEnd - yStart
    if (span <= 0) return false
    val step = max(1, span / 16)
    var y = yStart
    while (y < yEnd) {
        if (!isNearBlackArgb(pixels[y * width + x])) return false
        y += step
    }
    return isNearBlackArgb(pixels[(yEnd - 1) * width + x])
}

private fun isNearBlackArgb(argb: Int): Boolean {
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return r <= NEAR_BLACK_CHANNEL_THRESHOLD &&
        g <= NEAR_BLACK_CHANNEL_THRESHOLD &&
        b <= NEAR_BLACK_CHANNEL_THRESHOLD
}

internal fun extractHeroEdgeColors(
    pixels: IntArray,
    width: Int,
    height: Int
): HeroEdgeColors {
    if (width <= 0 || height <= 0 || pixels.isEmpty()) {
        return HeroEdgeColors(FALLBACK_DARK_ARGB, FALLBACK_DARK_ARGB, FALLBACK_DARK_ARGB)
    }
    val band1End = (height / 3).coerceAtLeast(1)
    val band2End = ((height * 2) / 3).coerceAtLeast(band1End)

    val topColor = if (height >= 3) {
        averageBandColor(pixels, width, 0, band1End)
    } else {
        averageBandColor(pixels, width, 0, height)
    }
    val middleColor = if (height >= 3) {
        averageBandColor(pixels, width, band1End, band2End.coerceAtMost(height))
    } else {
        topColor
    }
    val bottomColor = if (height >= 3) {
        averageBandColor(pixels, width, band2End.coerceAtMost(height - 1), height)
    } else {
        topColor
    }

    return HeroEdgeColors(
        topArgb = topColor,
        middleArgb = middleColor,
        bottomArgb = bottomColor
    )
}

private fun averageBandColor(
    pixels: IntArray,
    width: Int,
    yStart: Int,
    yEnd: Int
): Int {
    if (yStart >= yEnd) return FALLBACK_DARK_ARGB
    var weightedR = 0L
    var weightedG = 0L
    var weightedB = 0L
    var totalWeight = 0L

    var rawR = 0L
    var rawG = 0L
    var rawB = 0L
    var rawCount = 0L

    for (y in yStart until yEnd) {
        val rowOffset = y * width
        for (x in 0 until width) {
            val argb = pixels[rowOffset + x]
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF

            rawR += r
            rawG += g
            rawB += b
            rawCount++

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val luma = (r * 3 + g * 6 + b) / 10
            if (luma in 21..239) {
                val weight = 1L + ((maxC - minC) / 16).toLong()
                weightedR += r * weight
                weightedG += g * weight
                weightedB += b * weight
                totalWeight += weight
            }
        }
    }

    if (rawCount == 0L) return FALLBACK_DARK_ARGB
    val rOut: Int
    val gOut: Int
    val bOut: Int
    if (totalWeight > 0L) {
        rOut = (weightedR / totalWeight).toInt().coerceIn(0, 255)
        gOut = (weightedG / totalWeight).toInt().coerceIn(0, 255)
        bOut = (weightedB / totalWeight).toInt().coerceIn(0, 255)
    } else {
        rOut = (rawR / rawCount).toInt().coerceIn(0, 255)
        gOut = (rawG / rawCount).toInt().coerceIn(0, 255)
        bOut = (rawB / rawCount).toInt().coerceIn(0, 255)
    }
    return (0xFF shl 24) or (rOut shl 16) or (gOut shl 8) or bOut
}

internal fun blurArgbPixels(
    pixels: IntArray,
    width: Int,
    height: Int,
    radius: Int
): IntArray {
    if (width <= 0 || height <= 0 || pixels.size < width * height || radius <= 0) {
        return pixels.copyOf()
    }
    val temp = IntArray(width * height)
    val current = pixels.copyOf()

    repeat(2) {
        boxBlurHorizontal(current, temp, width, height, radius)
        boxBlurVertical(temp, current, width, height, radius)
    }
    return current
}

private fun boxBlurHorizontal(
    src: IntArray,
    dst: IntArray,
    width: Int,
    height: Int,
    radius: Int
) {
    val window = radius * 2 + 1
    for (y in 0 until height) {
        val rowOffset = y * width
        var rSum = 0
        var gSum = 0
        var bSum = 0

        for (dx in -radius..radius) {
            val px = src[rowOffset + dx.coerceIn(0, width - 1)]
            rSum += (px ushr 16) and 0xFF
            gSum += (px ushr 8) and 0xFF
            bSum += px and 0xFF
        }

        for (x in 0 until width) {
            dst[rowOffset + x] = (0xFF shl 24) or
                ((rSum / window) shl 16) or
                ((gSum / window) shl 8) or
                (bSum / window)

            val outX = (x - radius).coerceIn(0, width - 1)
            val inX = (x + radius + 1).coerceIn(0, width - 1)
            val outPx = src[rowOffset + outX]
            val inPx = src[rowOffset + inX]

            rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
            gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
            bSum += (inPx and 0xFF) - (outPx and 0xFF)
        }
    }
}

private fun boxBlurVertical(
    src: IntArray,
    dst: IntArray,
    width: Int,
    height: Int,
    radius: Int
) {
    val window = radius * 2 + 1
    for (x in 0 until width) {
        var rSum = 0
        var gSum = 0
        var bSum = 0

        for (dy in -radius..radius) {
            val px = src[dy.coerceIn(0, height - 1) * width + x]
            rSum += (px ushr 16) and 0xFF
            gSum += (px ushr 8) and 0xFF
            bSum += px and 0xFF
        }

        for (y in 0 until height) {
            dst[y * width + x] = (0xFF shl 24) or
                ((rSum / window) shl 16) or
                ((gSum / window) shl 8) or
                (bSum / window)

            val outY = (y - radius).coerceIn(0, height - 1)
            val inY = (y + radius + 1).coerceIn(0, height - 1)
            val outPx = src[outY * width + x]
            val inPx = src[inY * width + x]

            rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
            gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
            bSum += (inPx and 0xFF) - (outPx and 0xFF)
        }
    }
}