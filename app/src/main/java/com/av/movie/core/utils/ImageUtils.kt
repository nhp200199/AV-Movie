package com.av.movie.core.utils

private const val TMDB_IMAGE_BASE_URL = "https://image.tmdb.org/t/p"
private const val POSTER_SIZE = "w440_and_h660_face"
private const val BACKDROP_SIZE = "w250_and_h141_face"
private const val CAST_PROFILE_SIZE = "w138_and_h175_face"

private fun buildTmdbImageUrl(size: String, path: String?): String {
    val trimmed = path?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
    val normalizedPath = if (trimmed.startsWith("/")) trimmed else "/$trimmed"
    return "$TMDB_IMAGE_BASE_URL/$size$normalizedPath"
}

fun getFullPosterPath(path: String): String =
    buildTmdbImageUrl(POSTER_SIZE, path)

fun getFullBackdropPath(path: String): String =
    buildTmdbImageUrl(BACKDROP_SIZE, path)

fun getCastProfilePath(path: String?): String =
    buildTmdbImageUrl(CAST_PROFILE_SIZE, path)