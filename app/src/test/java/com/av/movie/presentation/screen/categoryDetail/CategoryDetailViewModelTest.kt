package com.av.movie.presentation.screen.categoryDetail

import androidx.lifecycle.SavedStateHandle
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.MovieListingSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryDetailViewModelTest {

    @Test
    fun resolveMovieListingSource_returnsByCategoryWhenCategoryPresent() {
        val handle = SavedStateHandle(mapOf("category" to Category.TOP_RATED))

        val source = resolveMovieListingSource(handle)

        assertEquals(MovieListingSource.ByCategory(Category.TOP_RATED), source)
    }

    @Test
    fun resolveMovieListingSource_returnsByGenreWhenGenreIdPresent() {
        val handle = SavedStateHandle(mapOf("genreId" to 28, "genreName" to "Action"))

        val source = resolveMovieListingSource(handle)

        assertEquals(MovieListingSource.ByGenre(28), source)
    }

    @Test
    fun resolveMovieListingSource_returnsNullWhenNeitherArgumentPresent() {
        val handle = SavedStateHandle()

        val source = resolveMovieListingSource(handle)

        assertNull(source)
    }
}