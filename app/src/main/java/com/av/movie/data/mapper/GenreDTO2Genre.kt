package com.av.movie.data.mapper

import com.av.movie.data.model.GenreDTO
import com.av.movie.domain.model.Genre
import java.util.Locale
import javax.inject.Inject

private val VIETNAMESE_GENRE_PREFIX_REGEX = Regex("^phim\\s+", RegexOption.IGNORE_CASE)
private val VIETNAMESE_LOCALE = Locale.forLanguageTag("vi")

internal fun normalizeGenreName(rawName: String?): String {
    val trimmed = rawName.orEmpty().trim()
    if (trimmed.isEmpty()) return ""
    val stripped = trimmed.replaceFirst(VIETNAMESE_GENRE_PREFIX_REGEX, "").trimStart()
    if (stripped.isEmpty()) return trimmed
    return stripped.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(VIETNAMESE_LOCALE) else ch.toString()
    }
}

class GenreDTO2Genre @Inject constructor() : Mapper<GenreDTO, @JvmSuppressWildcards List<Genre>> {
    override fun map(input: GenreDTO): List<Genre> {
        return input.genres.orEmpty().map {
            Genre(
                id = it.id,
                name = normalizeGenreName(it.name)
            )
        }
    }
}