package com.av.movie.core.network

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Test

class HttpClientBuilderTest {

    @Test
    fun resolveLoggingLevel_returnsBodyInDebugAndNoneInRelease() {
        assertEquals(
            HttpLoggingInterceptor.Level.BODY,
            HttpClientBuilder.resolveLoggingLevel(isDebug = true)
        )
        assertEquals(
            HttpLoggingInterceptor.Level.NONE,
            HttpClientBuilder.resolveLoggingLevel(isDebug = false)
        )
    }

    @Test
    fun defaultBuilder_configuresBoundedTimeoutsAndHigherPerHostConcurrency() {
        val fakeNetworkManager = object : INetworkManager {
            override fun isNetworkConnected(): Boolean = true
            override fun observeIsNetworkConnected(): Flow<Boolean> = flowOf(true)
        }

        val client = HttpClientBuilder.default(fakeNetworkManager, "token").build()

        assertEquals(HttpClientBuilder.DEFAULT_CONNECT_TIMEOUT_SEC.toInt() * 1_000, client.connectTimeoutMillis)
        assertEquals(HttpClientBuilder.DEFAULT_READ_WRITE_TIMEOUT_SEC.toInt() * 1_000, client.readTimeoutMillis)
        assertEquals(HttpClientBuilder.DEFAULT_READ_WRITE_TIMEOUT_SEC.toInt() * 1_000, client.writeTimeoutMillis)
        assertEquals(HttpClientBuilder.DEFAULT_CALL_TIMEOUT_SEC.toInt() * 1_000, client.callTimeoutMillis)
        assertEquals(HttpClientBuilder.DEFAULT_MAX_REQUESTS, client.dispatcher.maxRequests)
        assertEquals(HttpClientBuilder.DEFAULT_MAX_REQUESTS_PER_HOST, client.dispatcher.maxRequestsPerHost)
    }
}