package com.av.movie.core.network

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
}