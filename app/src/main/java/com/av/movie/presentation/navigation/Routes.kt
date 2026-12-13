package com.av.movie.presentation.navigation

import com.av.movie.domain.model.Category
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.util.Base64

@Serializable
object Main

@Serializable
object Home
@Serializable
object Explore
@Serializable
object Search
@Serializable
object ExploreFilter
@Serializable
object GenreFilter
@Serializable
object YearFilter
@Serializable
object CountryFilter
@Serializable
object Setting
@Serializable
object Favourites
@Serializable
object Download

@Serializable
data class CategoryDetail(val category: Category)

@Serializable
data class GenreDetail(val genreId: Int, val genreName: String)

@Serializable
object NestedHome
@Serializable
object ExploreNested
@Serializable
object FavouritesNested

@Serializable
data class MovieDetail(val movie: MovieNavPayload)

@Serializable
data class VideoFallbackSource(
    val videoId: String,
    val title: String,
    val subtitle: String = ""
)

@Serializable
data class VideoPlayer(
    val videoId: String,
    val title: String = "",
    val subtitle: String = "",
    val movieId: Int = -1,
    val movieTitle: String = "",
    val movieTitleEn: String = "",
    val backdropPath: String = "",
    val startSeconds: Float = 0f,
    val trackProgress: Boolean = false,
    val entrySource: String = "movie_detail",
    val fallbackSourcesEncoded: String = ""
)

private val fallbackJson = Json { ignoreUnknownKeys = true }

internal fun encodeFallbackSources(sources: List<VideoFallbackSource>): String {
    if (sources.isEmpty()) return ""
    val json = fallbackJson.encodeToString(ListSerializer(VideoFallbackSource.serializer()), sources)
    return Base64.getUrlEncoder().withoutPadding()
        .encodeToString(json.toByteArray(StandardCharsets.UTF_8))
}

internal fun decodeFallbackSources(encoded: String): List<VideoFallbackSource> {
    if (encoded.isBlank()) return emptyList()
    return runCatching {
        val bytes = Base64.getUrlDecoder().decode(encoded)
        val json = String(bytes, StandardCharsets.UTF_8)
        fallbackJson.decodeFromString(ListSerializer(VideoFallbackSource.serializer()), json)
    }.getOrDefault(emptyList())
}