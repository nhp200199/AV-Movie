package com.av.movie.data.mapper

import com.av.movie.data.model.GenreDTO
import com.av.movie.data.model.GenreItemDTO
import com.av.movie.domain.model.Genre
import org.junit.Assert.assertEquals
import org.junit.Test

class GenreDTO2GenreTest {

    private val mapper = GenreDTO2Genre()

    @Test
    fun map_stripsLeadingPhimPrefixInVietnameseGenres() {
        val dto = GenreDTO(
            genres = listOf(
                GenreItemDTO(id = 28, name = "Phim Hành Động"),
                GenreItemDTO(id = 27, name = "  phim   kinh dị "),
                GenreItemDTO(id = 10770, name = "Chương Trình Truyền Hình"),
                GenreItemDTO(id = 12, name = "Action"),
                GenreItemDTO(id = 999, name = "Phim"),
                GenreItemDTO(id = 1000, name = null)
            )
        )

        val result = mapper.map(dto)

        assertEquals(
            listOf(
                Genre(id = 28, name = "Hành Động"),
                Genre(id = 27, name = "Kinh dị"),
                Genre(id = 10770, name = "Chương Trình Truyền Hình"),
                Genre(id = 12, name = "Action"),
                Genre(id = 999, name = "Phim"),
                Genre(id = 1000, name = "")
            ),
            result
        )
    }

    @Test
    fun map_handlesNullGenresList() {
        val result = mapper.map(GenreDTO(genres = null))
        assertEquals(emptyList<Genre>(), result)
    }
}