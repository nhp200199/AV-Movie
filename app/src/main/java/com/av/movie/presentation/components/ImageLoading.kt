package com.av.movie.presentation.components

import android.content.Context
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.size.Size
import kotlinx.coroutines.flow.distinctUntilChanged

private const val DEFAULT_LIST_PREFETCH_AHEAD = 8
private const val DEFAULT_LIST_PREFETCH_BEHIND = 2
private const val DEFAULT_GRID_PREFETCH_AHEAD = 10
private const val DEFAULT_GRID_PREFETCH_BEHIND = 4
private const val DEFAULT_CAROUSEL_PREFETCH_AHEAD = 3
private const val DEFAULT_CAROUSEL_PREFETCH_BEHIND = 1
private const val MAX_TRACKED_PREFETCH_URLS = 64

/**
 * Builds a thumbnail [ImageRequest] with fixed [Size.ORIGINAL] and explicit cache keys.
 *
 * TMDB endpoints already return right-sized thumbnails (w440x660, w250x141, w138x175), so fixing
 * [Size.ORIGINAL] avoids waiting on Compose layout measurement (`ConstraintsSizeResolver`), allows
 * synchronous MemoryCache hits when scrolling back and forth (preventing placeholder flashes), and
 * guarantees prefetched requests share the exact same cache key as [coil3.compose.AsyncImage].
 */
fun buildThumbnailImageRequest(
    context: Context,
    url: String
): ImageRequest = buildCachedImageRequest(
    context = context,
    url = url,
    allowHardware = true,
    memoryCacheKeySuffix = ""
)

/**
 * Builds a software-backed [ImageRequest] for the movie detail hero so pixel analysis and
 * downsampled blurring can safely read pixels while reusing the shared disk cache.
 */
fun buildHeroImageRequest(
    context: Context,
    url: String
): ImageRequest = buildCachedImageRequest(
    context = context,
    url = url,
    allowHardware = false,
    memoryCacheKeySuffix = HERO_SOFTWARE_CACHE_KEY_SUFFIX
)

private fun buildCachedImageRequest(
    context: Context,
    url: String,
    allowHardware: Boolean,
    memoryCacheKeySuffix: String
): ImageRequest {
    val normalizedUrl = url.trim()
    val builder = ImageRequest.Builder(context)
        .data(normalizedUrl.ifEmpty { null })
        .size(Size.ORIGINAL)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .networkCachePolicy(CachePolicy.ENABLED)
        .allowHardware(allowHardware)
        .allowRgb565(allowHardware)

    if (normalizedUrl.isNotEmpty()) {
        builder.memoryCacheKey(normalizedUrl + memoryCacheKeySuffix)
        builder.diskCacheKey(normalizedUrl)
    }

    return builder.build()
}

@Composable
fun rememberThumbnailImageRequest(url: String): ImageRequest {
    val context = LocalContext.current
    return remember(url, context) {
        buildThumbnailImageRequest(context, url)
    }
}

@Composable
fun rememberHeroImageRequest(url: String): ImageRequest {
    val context = LocalContext.current
    return remember(url, context) {
        buildHeroImageRequest(context, url)
    }
}

private const val HERO_SOFTWARE_CACHE_KEY_SUFFIX = "#hero_sw"

internal fun computePrefetchIndices(
    visibleRange: IntRange?,
    totalCount: Int,
    aheadCount: Int = DEFAULT_LIST_PREFETCH_AHEAD,
    behindCount: Int = DEFAULT_LIST_PREFETCH_BEHIND
): List<Int> {
    if (totalCount <= 0) return emptyList()
    if (visibleRange == null || visibleRange.isEmpty()) {
        val initialLimit = minOf(totalCount, aheadCount.coerceAtLeast(0))
        return (0 until initialLimit).toList()
    }

    val clampedFirst = visibleRange.first.coerceIn(0, totalCount - 1)
    val clampedLast = visibleRange.last.coerceIn(0, totalCount - 1)
    val result = ArrayList<Int>(aheadCount.coerceAtLeast(0) + behindCount.coerceAtLeast(0))

    if (aheadCount > 0) {
        val aheadStart = clampedLast + 1
        val aheadEnd = minOf(totalCount - 1, clampedLast + aheadCount)
        for (index in aheadStart..aheadEnd) {
            result.add(index)
        }
    }

    if (behindCount > 0) {
        val behindStart = maxOf(0, clampedFirst - behindCount)
        val behindEnd = clampedFirst - 1
        for (index in behindEnd downTo behindStart) {
            result.add(index)
        }
    }

    return result
}

internal fun computeCircularPrefetchIndices(
    currentIndex: Int,
    totalCount: Int,
    aheadCount: Int = DEFAULT_CAROUSEL_PREFETCH_AHEAD,
    behindCount: Int = DEFAULT_CAROUSEL_PREFETCH_BEHIND
): List<Int> {
    if (totalCount <= 1) return emptyList()
    val normalizedCurrent = ((currentIndex % totalCount) + totalCount) % totalCount
    val result = LinkedHashSet<Int>()

    val maxAhead = minOf(aheadCount.coerceAtLeast(0), totalCount - 1)
    for (offset in 1..maxAhead) {
        val target = (normalizedCurrent + offset) % totalCount
        if (target != normalizedCurrent) result.add(target)
    }

    val maxBehind = minOf(behindCount.coerceAtLeast(0), totalCount - 1)
    for (offset in 1..maxBehind) {
        val target = ((normalizedCurrent - offset) % totalCount + totalCount) % totalCount
        if (target != normalizedCurrent) result.add(target)
    }

    return result.toList()
}

private fun enqueuePrefetchUrls(
    context: Context,
    urls: List<String>,
    recentEnqueuedUrls: LinkedHashSet<String>
) {
    if (urls.isEmpty()) return
    val imageLoader = SingletonImageLoader.get(context)
    val memoryCache = imageLoader.memoryCache

    for (rawUrl in urls) {
        val url = rawUrl.trim()
        if (url.isEmpty()) continue
        if (memoryCache?.get(MemoryCache.Key(url)) != null) continue
        if (!recentEnqueuedUrls.add(url)) continue

        if (recentEnqueuedUrls.size > MAX_TRACKED_PREFETCH_URLS) {
            val iterator = recentEnqueuedUrls.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }

        imageLoader.enqueue(buildThumbnailImageRequest(context, url))
    }
}

@Composable
fun PrefetchLazyListImages(
    listState: LazyListState,
    itemCount: Int,
    imageUrlAt: (Int) -> String,
    aheadCount: Int = DEFAULT_LIST_PREFETCH_AHEAD,
    behindCount: Int = DEFAULT_LIST_PREFETCH_BEHIND
) {
    if (LocalInspectionMode.current || itemCount <= 0) return

    val context = LocalContext.current
    val currentUrlProvider by rememberUpdatedState(imageUrlAt)
    val recentEnqueuedUrls = remember(listState) { LinkedHashSet<String>() }

    LaunchedEffect(listState, itemCount, aheadCount, behindCount) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) null else visible.first().index..visible.last().index
        }
            .distinctUntilChanged()
            .collect { visibleRange ->
                val indices = computePrefetchIndices(
                    visibleRange = visibleRange,
                    totalCount = itemCount,
                    aheadCount = aheadCount,
                    behindCount = behindCount
                )
                val urls = indices.mapNotNull { idx ->
                    if (idx in 0 until itemCount) currentUrlProvider(idx) else null
                }
                enqueuePrefetchUrls(context, urls, recentEnqueuedUrls)
            }
    }
}

@Composable
fun PrefetchLazyGridImages(
    gridState: LazyGridState,
    itemCount: Int,
    imageUrlAt: (Int) -> String,
    aheadCount: Int = DEFAULT_GRID_PREFETCH_AHEAD,
    behindCount: Int = DEFAULT_GRID_PREFETCH_BEHIND
) {
    if (LocalInspectionMode.current || itemCount <= 0) return

    val context = LocalContext.current
    val currentUrlProvider by rememberUpdatedState(imageUrlAt)
    val recentEnqueuedUrls = remember(gridState) { LinkedHashSet<String>() }

    LaunchedEffect(gridState, itemCount, aheadCount, behindCount) {
        snapshotFlow {
            val visible = gridState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) null else visible.first().index..visible.last().index
        }
            .distinctUntilChanged()
            .collect { visibleRange ->
                val indices = computePrefetchIndices(
                    visibleRange = visibleRange,
                    totalCount = itemCount,
                    aheadCount = aheadCount,
                    behindCount = behindCount
                )
                val urls = indices.mapNotNull { idx ->
                    if (idx in 0 until itemCount) currentUrlProvider(idx) else null
                }
                enqueuePrefetchUrls(context, urls, recentEnqueuedUrls)
            }
    }
}

@Composable
fun PrefetchCircularImages(
    currentIndex: Int,
    itemCount: Int,
    imageUrlAt: (Int) -> String,
    aheadCount: Int = DEFAULT_CAROUSEL_PREFETCH_AHEAD,
    behindCount: Int = DEFAULT_CAROUSEL_PREFETCH_BEHIND
) {
    if (LocalInspectionMode.current || itemCount <= 1) return

    val context = LocalContext.current
    val currentUrlProvider by rememberUpdatedState(imageUrlAt)
    val recentEnqueuedUrls = remember { LinkedHashSet<String>() }

    LaunchedEffect(currentIndex, itemCount, aheadCount, behindCount) {
        val indices = computeCircularPrefetchIndices(
            currentIndex = currentIndex,
            totalCount = itemCount,
            aheadCount = aheadCount,
            behindCount = behindCount
        )
        val urls = indices.map { idx -> currentUrlProvider(idx) }
        enqueuePrefetchUrls(context, urls, recentEnqueuedUrls)
    }
}