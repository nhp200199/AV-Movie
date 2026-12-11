package com.av.movie.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedMovieTest {

    @Test
    fun toMovie_mapsFieldsCorrectlyAndSetsIsFavoriteTrue() {
        val savedMovie = SavedMovie(
            movieId = 558449,
            title = "Gladiator II",
            posterPath = "/poster.jpg",
            backdropPath = "/backdrop.jpg",
            voteAverage = 7.8,
            releaseDate = "2024-11-13",
            savedAtMillis = 123_456L
        )

        val movie = savedMovie.toMovie()

        assertEquals(558449, movie.id)
        assertEquals("Gladiator II", movie.title)
        assertEquals("Gladiator II", movie.originalTitle)
        assertEquals("/poster.jpg", movie.posterPath)
        assertEquals("/backdrop.jpg", movie.backdropPath)
        assertEquals(7.8, movie.voteAverage, 0.001)
        assertEquals("2024-11-13", movie.releaseDate)
        assertTrue(movie.isFavorite)
        assertFalse(movie.adult)
        assertFalse(movie.video)
        assertTrue(movie.genreIds.isEmpty())
        assertEquals("", movie.originalLanguage)
        assertEquals("", movie.overview)
        assertEquals(0.0, movie.popularity, 0.001)
        assertEquals(0, movie.voteCount)
    }
}