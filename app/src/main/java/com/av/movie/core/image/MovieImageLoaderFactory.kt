package com.av.movie.core.image

import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.allowRgb565
import coil3.request.crossfade
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object MovieImageLoaderFactory {

    private const val MEMORY_CACHE_PERCENT = 0.30
    private const val DISK_CACHE_MAX_SIZE_BYTES = 200L * 1024 * 1024 // 200 MB
    private const val DISK_CACHE_DIR = "image_cache"
    private const val CROSSFADE_DURATION_MS = 180
    private const val MAX_REQUESTS = 64
    private const val MAX_REQUESTS_PER_HOST = 12
    private const val MAX_IDLE_CONNECTIONS = 10
    private const val KEEP_ALIVE_MINUTES = 5L
    private const val CONNECT_TIMEOUT_SECONDS = 10L
    private const val READ_TIMEOUT_SECONDS = 15L

    fun create(context: PlatformContext): ImageLoader {
        val appContext = (context as Context).applicationContext
        return ImageLoader.Builder(appContext)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(appContext, MEMORY_CACHE_PERCENT)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(appContext.cacheDir.resolve(DISK_CACHE_DIR))
                    .maxSizeBytes(DISK_CACHE_MAX_SIZE_BYTES)
                    .build()
            }
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { createImageOkHttpClient() }
                    )
                )
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .allowRgb565(true)
            .crossfade(CROSSFADE_DURATION_MS)
            .build()
    }

    private fun createImageOkHttpClient(): OkHttpClient {
        val dispatcher = Dispatcher().apply {
            maxRequests = MAX_REQUESTS
            maxRequestsPerHost = MAX_REQUESTS_PER_HOST
        }
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(
                ConnectionPool(
                    MAX_IDLE_CONNECTIONS,
                    KEEP_ALIVE_MINUTES,
                    TimeUnit.MINUTES
                )
            )
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }
}