package com.av.movie.data.mapper

import com.av.movie.data.model.GenreItemDTO
import com.av.movie.data.model.MovieDetailDTO
import org.junit.Assert.assertEquals
import org.junit.Test

class MovieDetailDTO2MovieTest {

    private val mapper = MovieDetailDTO2Movie()

    @Test
    fun map_normalizesGenreNamesAndHandlesNullFields() {
        val dto = MovieDetailDTO(
            id = 550,
            title = "Fight Club",
            genres = listOf(
                GenreItemDTO(id = 18, name = "Phim Chính Kịch"),
                GenreItemDTO(id = 53, name = "Phim Gây Cấn")
            )
        )

        val detail = mapper.map(dto)

        assertEquals("Chính Kịch", detail.genres[0].name)
        assertEquals("Gây Cấn", detail.genres[1].name)
        assertEquals("", detail.overview)
        assertEquals("", detail.releaseDate)
        assertEquals("", detail.country)
    }
}