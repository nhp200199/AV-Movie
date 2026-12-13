package com.av.movie.core.network

import com.av.avmovie.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

class HttpClientBuilder {
    companion object {
        private const val SUPABASE_CONNECT_TIMEOUT_SEC = 15L
        private const val SUPABASE_READ_WRITE_TIMEOUT_SEC = 30L
        private const val SUPABASE_CALL_TIMEOUT_SEC = 35L

        internal fun resolveLoggingLevel(isDebug: Boolean = BuildConfig.DEBUG): HttpLoggingInterceptor.Level =
            if (isDebug) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE

        private fun baseBuilder(networkManager: INetworkManager): OkHttpClient.Builder {
            val networkMonitorInterceptor = NetworkMonitorInterceptor(networkManager)
            val logging = HttpLoggingInterceptor().apply {
                setLevel(resolveLoggingLevel())
            }

            return OkHttpClient.Builder()
                .addInterceptor(logging)
                .addInterceptor(networkMonitorInterceptor)
        }

        private fun headerAuthInterceptor(
            bearerToken: String,
            apiKey: String? = null
        ): Interceptor = Interceptor { chain ->
            val builder = chain.request().newBuilder()
            val trimmedKey = apiKey?.trim().orEmpty()
            if (trimmedKey.isNotEmpty()) {
                builder.addHeader("apikey", trimmedKey)
            }
            val trimmedToken = bearerToken.trim()
            if (trimmedToken.isNotEmpty()) {
                builder.addHeader("Authorization", "Bearer $trimmedToken")
            }
            chain.proceed(builder.build())
        }

        fun default(networkManager: INetworkManager, bearerToken: String): OkHttpClient.Builder {
            return baseBuilder(networkManager)
                .addInterceptor(headerAuthInterceptor(bearerToken = bearerToken))
        }

        fun supabase(networkManager: INetworkManager, anonKey: String): OkHttpClient.Builder {
            return baseBuilder(networkManager)
                .connectTimeout(SUPABASE_CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
                .readTimeout(SUPABASE_READ_WRITE_TIMEOUT_SEC, TimeUnit.SECONDS)
                .writeTimeout(SUPABASE_READ_WRITE_TIMEOUT_SEC, TimeUnit.SECONDS)
                .callTimeout(SUPABASE_CALL_TIMEOUT_SEC, TimeUnit.SECONDS)
                .addInterceptor(headerAuthInterceptor(bearerToken = anonKey, apiKey = anonKey))
        }
    }
}