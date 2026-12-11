package com.av.movie.data.mapper

import com.av.movie.data.model.MoviePreviewDTO
import com.av.movie.data.model.PagingDTO
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MoviePreviewDTO2MovieTest {

    private val mapper = MoviePreviewDTO2Movie()
    private val gson = Gson()

    @Test
    fun map_handlesGsonDeserializedMovieWithNullAndMissingFields() {
        val json = """
            {
              "page": 1,
              "results": [
                {
                  "id": 12345,
                  "title": "Việt Nam",
                  "genre_ids": null,
                  "backdrop_path": null,
                  "poster_path": null,
                  "release_date": null,
                  "overview": null,
                  "original_language": null,
                  "original_title": null
                },
                {
                  "id": 67890,
                  "title": "Minimal Entry"
                }
              ],
              "total_pages": 1,
              "total_results": 2
            }
        """.trimIndent()

        val pagingType = object : TypeToken<PagingDTO<MoviePreviewDTO>>() {}.type
        val paging: PagingDTO<MoviePreviewDTO> = gson.fromJson(json, pagingType)
        val movies = paging.results.orEmpty().map(mapper::map)

        assertEquals(2, movies.size)

        val first = movies[0]
        assertEquals(12345, first.id)
        assertEquals("Việt Nam", first.title)
        assertEquals(emptyList<Int>(), first.genreIds)
        assertEquals("", first.backdropPath)
        assertEquals("", first.posterPath)
        assertEquals("", first.releaseDate)
        assertEquals("", first.overview)
        assertEquals("", first.originalLanguage)
        assertEquals("", first.originalTitle)
        assertFalse(first.adult)
        assertFalse(first.video)
        assertEquals(0.0, first.popularity, 0.0)
        assertEquals(0.0, first.voteAverage, 0.0)
        assertEquals(0, first.voteCount)

        val second = movies[1]
        assertEquals(67890, second.id)
        assertEquals("Minimal Entry", second.title)
        assertEquals(emptyList<Int>(), second.genreIds)
    }
}