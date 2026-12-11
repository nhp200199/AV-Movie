package com.av.movie.di

import android.content.Context
import com.av.avmovie.BuildConfig
import com.av.movie.core.network.HttpClientBuilder
import com.av.movie.core.network.INetworkManager
import com.av.movie.core.network.NetworkAdapterFactory
import com.av.movie.core.network.NetworkManager
import com.av.movie.data.api.ActorApi
import com.av.movie.data.api.MovieApi
import com.av.movie.data.api.MovieRecapApi
import com.av.movie.data.repository.SupabaseConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun networkManager(@ApplicationContext context: Context): INetworkManager =
        NetworkManager(context)

    @Provides
    @Singleton
    fun retrofit(networkManager: INetworkManager): Retrofit = Retrofit.Builder()
        .baseUrl(normalizeBaseUrl(BuildConfig.TMDB_BASE_URL, "https://api.themoviedb.org/3/"))
        .client(HttpClientBuilder.default(networkManager, BuildConfig.TMDB_API_TOKEN).build())
        .addConverterFactory(GsonConverterFactory.create())
        .addCallAdapterFactory(NetworkAdapterFactory())
        .build()

    @Provides
    @Singleton
    @Named("supabase")
    fun supabaseRetrofit(networkManager: INetworkManager): Retrofit = Retrofit.Builder()
        .baseUrl(normalizeBaseUrl(BuildConfig.SUPABASE_URL, "https://placeholder.supabase.co/"))
        .client(HttpClientBuilder.supabase(networkManager, BuildConfig.SUPABASE_ANON_KEY).build())
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    @Provides
    @Singleton
    fun movieApi(retrofit: Retrofit): MovieApi =
        retrofit.create(MovieApi::class.java)

    @Provides
    @Singleton
    fun actorApi(retrofit: Retrofit): ActorApi =
        retrofit.create(ActorApi::class.java)

    @Provides
    @Singleton
    fun supabaseConfig(): SupabaseConfig = SupabaseConfig(
        url = BuildConfig.SUPABASE_URL,
        anonKey = BuildConfig.SUPABASE_ANON_KEY
    )

    @Provides
    @Singleton
    fun movieRecapApi(@Named("supabase") retrofit: Retrofit): MovieRecapApi =
        retrofit.create(MovieRecapApi::class.java)
}

internal fun normalizeBaseUrl(rawUrl: String, fallbackUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return fallbackUrl
    val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
    return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
}