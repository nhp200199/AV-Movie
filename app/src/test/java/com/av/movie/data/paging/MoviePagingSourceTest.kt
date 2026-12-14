package com.av.movie.data.paging

import androidx.paging.PagingSource
import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.Cast
import com.av.movie.domain.model.Category
import com.av.movie.domain.model.Genre
import com.av.movie.domain.model.Movie
import com.av.movie.domain.model.MovieDetail
import com.av.movie.domain.model.MovieDiscoverFilter
import com.av.movie.domain.model.MovieListingSource
import com.av.movie.domain.model.MoviePage
import com.av.movie.domain.model.Video
import com.av.movie.domain.repository.MovieRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class MoviePagingSourceTest {

    @Test
    fun loadByGenre_firstPageWithMorePages_returnsPrevNullAndNextPage() = runBlocking {
        val movies = listOf(sampleMovie(1), sampleMovie(2))
        val repository = FakeMovieRepository(
            moviesByGenreHandler = { genreId, page ->
                assertEquals(28, genreId)
                assertEquals(1, page)
                ResultData.Success(MoviePage(movies = movies, page = 1, totalPages = 3))
            }
        )
        val pagingSource = MoviePagingSource(
            movieRepository = repository,
            source = MovieListingSource.ByGenre(genreId = 28)
        )

        val result = pagingSource.load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false)
        )

        assertTrue(result is PagingSource.LoadResult.Page)
        val pageResult = result as PagingSource.LoadResult.Page
        assertEquals(movies, pageResult.data)
        assertNull(pageResult.prevKey)
        assertEquals(2, pageResult.nextKey)
    }

    @Test
    fun loadByGenre_middlePage_returnsPrevAndNextKeys() = runBlocking {
        val movies = listOf(sampleMovie(3))
        val repository = FakeMovieRepository(
            moviesByGenreHandler = { _, page ->
                ResultData.Success(MoviePage(movies = movies, page = page, totalPages = 3))
            }
        )
        val pagingSource = MoviePagingSource(
            movieRepository = repository,
            source = MovieListingSource.ByGenre(genreId = 12)
        )

        val result = pagingSource.load(
            PagingSource.LoadParams.Append(key = 2, loadSize = 20, placeholdersEnabled = false)
        )

        val pageResult = result as PagingSource.LoadResult.Page
        assertEquals(1, pageResult.prevKey)
        assertEquals(3, pageResult.nextKey)
    }

    @Test
    fun loadByGenre_lastPage_returnsNullNextKey() = runBlocking {
        val movies = listOf(sampleMovie(4))
        val repository = FakeMovieRepository(
            moviesByGenreHandler = { _, page ->
                ResultData.Success(MoviePage(movies = movies, page = page, totalPages = 2))
            }
        )
        val pagingSource = MoviePagingSource(
            movieRepository = repository,
            source = MovieListingSource.ByGenre(genreId = 16)
        )

        val result = pagingSource.load(
            PagingSource.LoadParams.Append(key = 2, loadSize = 20, placeholdersEnabled = false)
        )

        val pageResult = result as PagingSource.LoadResult.Page
        assertEquals(1, pageResult.prevKey)
        assertNull(pageResult.nextKey)
    }

    @Test
    fun loadByGenre_emptyPage_returnsNullNextKey() = runBlocking {
        val repository = FakeMovieRepository(
            moviesByGenreHandler = { _, page ->
                ResultData.Success(MoviePage(movies = emptyList(), page = page, totalPages = 10))
            }
        )
        val pagingSource = MoviePagingSource(
            movieRepository = repository,
            source = MovieListingSource.ByGenre(genreId = 99)
        )

        val result = pagingSource.load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false)
        )

        val pageResult = result as PagingSource.LoadResult.Page
        assertTrue(pageResult.data.isEmpty())
        assertNull(pageResult.nextKey)
    }

    @Test
    fun loadByGenre_apiErrorAndOperationError_returnsLoadResultError() = runBlocking {
        val apiErrorSource = MoviePagingSource(
            movieRepository = FakeMovieRepository(
                moviesByGenreHandler = { _, _ -> ResultData.ApiError("Not found") }
            ),
            source = MovieListingSource.ByGenre(genreId = 28)
        )
        val apiResult = apiErrorSource.load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false)
        )
        assertTrue(apiResult is PagingSource.LoadResult.Error)

        val expectedException = IOException("No network")
        val opErrorSource = MoviePagingSource(
            movieRepository = FakeMovieRepository(
                moviesByGenreHandler = { _, _ -> ResultData.OperationError(expectedException) }
            ),
            source = MovieListingSource.ByGenre(genreId = 28)
        )
        val opResult = opErrorSource.load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false)
        )
        assertTrue(opResult is PagingSource.LoadResult.Error)
        assertEquals(expectedException, (opResult as PagingSource.LoadResult.Error).throwable)
    }

    @Test
    fun loadByCategory_popularAndTopRated_supportNextKeyAndStopWhenEmpty() = runBlocking {
        val popularSource = MoviePagingSource(
            movieRepository = FakeMovieRepository(
                popularHandler = { page ->
                    if (page == 1) ResultData.Success(listOf(sampleMovie(10)))
                    else ResultData.Success(emptyList())
                }
            ),
            source = MovieListingSource.ByCategory(Category.POPULAR)
        )

        val page1 = popularSource.load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false)
        ) as PagingSource.LoadResult.Page
        assertEquals(2, page1.nextKey)

        val page2 = popularSource.load(
            PagingSource.LoadParams.Append(key = 2, loadSize = 20, placeholdersEnabled = false)
        ) as PagingSource.LoadResult.Page
        assertNull(page2.nextKey)

        val topRatedSource = MoviePagingSource(
            movieRepository = FakeMovieRepository(
                topRatedHandler = { ResultData.Success(listOf(sampleMovie(20))) }
            ),
            source = MovieListingSource.ByCategory(Category.TOP_RATED)
        )
        val topRatedPage = topRatedSource.load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false)
        ) as PagingSource.LoadResult.Page
        assertEquals(listOf(20), topRatedPage.data.map { it.id })
    }

    @Test
    fun loadByCategory_animeHot_usesAnimeHotFilterAndRespectsTotalPages() = runBlocking {
        val page1Movies = listOf(sampleMovie(101), sampleMovie(102))
        val page2Movies = listOf(sampleMovie(103))
        var capturedFilter: MovieDiscoverFilter? = null
        val pagingSource = MoviePagingSource(
            movieRepository = FakeMovieRepository(
                discoverHandler = { filter, page ->
                    capturedFilter = filter
                    val movies = if (page == 1) page1Movies else page2Movies
                    ResultData.Success(MoviePage(movies = movies, page = page, totalPages = 2))
                }
            ),
            source = MovieListingSource.ByCategory(Category.ANIME_HOT)
        )

        val firstPage = pagingSource.load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false)
        ) as PagingSource.LoadResult.Page
        assertEquals(MovieDiscoverFilter.ANIME_HOT, capturedFilter)
        assertEquals(page1Movies, firstPage.data)
        assertNull(firstPage.prevKey)
        assertEquals(2, firstPage.nextKey)

        val lastPage = pagingSource.load(
            PagingSource.LoadParams.Append(key = 2, loadSize = 20, placeholdersEnabled = false)
        ) as PagingSource.LoadResult.Page
        assertEquals(page2Movies, lastPage.data)
        assertEquals(1, lastPage.prevKey)
        assertNull(lastPage.nextKey)
    }

    @Test
    fun loadByCategory_animeHot_propagatesError() = runBlocking {
        val pagingSource = MoviePagingSource(
            movieRepository = FakeMovieRepository(
                discoverHandler = { _, _ -> ResultData.ApiError("Discover failed") }
            ),
            source = MovieListingSource.ByCategory(Category.ANIME_HOT)
        )

        val result = pagingSource.load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false)
        )

        assertTrue(result is PagingSource.LoadResult.Error)
    }

    @Test
    fun loadByCategory_regionalDiscoverCategories_forwardExactDiscoverFilter() = runBlocking {
        val categories = listOf(
            Category.VIETNAMESE_CINEMA to MovieDiscoverFilter.VIETNAMESE_CINEMA,
            Category.CHINESE_HISTORICAL to MovieDiscoverFilter.CHINESE_HISTORICAL,
            Category.KOREAN_DRAMA to MovieDiscoverFilter.KOREAN_DRAMA
        )

        categories.forEach { (category, expectedFilter) ->
            var capturedFilter: MovieDiscoverFilter? = null
            val pagingSource = MoviePagingSource(
                movieRepository = FakeMovieRepository(
                    discoverHandler = { filter, page ->
                        capturedFilter = filter
                        ResultData.Success(MoviePage(listOf(sampleMovie(200)), page, 1))
                    }
                ),
                source = MovieListingSource.ByCategory(category)
            )

            val result = pagingSource.load(
                PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false)
            ) as PagingSource.LoadResult.Page

            assertEquals(expectedFilter, capturedFilter)
            assertEquals(listOf(200), result.data.map { it.id })
            assertNull(result.nextKey)
        }
    }

    private fun sampleMovie(id: Int) = Movie(
        id = id,
        title = "Movie $id",
        posterPath = "/poster_$id.jpg",
        backdropPath = "/backdrop_$id.jpg",
        overview = "Overview",
        voteAverage = 8.0,
        voteCount = 100,
        releaseDate = "2024-01-01",
        genreIds = listOf(28),
        adult = false,
        originalLanguage = "en",
        originalTitle = "Movie $id",
        popularity = 50.0,
        video = false
    )

    private class FakeMovieRepository(
        private val popularHandler: suspend (Int) -> ResultData<List<Movie>, String> = {
            ResultData.Success(emptyList())
        },
        private val topRatedHandler: suspend (Int) -> ResultData<List<Movie>, String> = {
            ResultData.Success(emptyList())
        },
        private val moviesByGenreHandler: suspend (Int, Int) -> ResultData<MoviePage, String> = { _, page ->
            ResultData.Success(MoviePage(emptyList(), page, 1))
        },
        private val discoverHandler: suspend (MovieDiscoverFilter, Int) -> ResultData<MoviePage, String> = { _, page ->
            ResultData.Success(MoviePage(emptyList(), page, 1))
        }
    ) : MovieRepository {
        override suspend fun getNowPlayingMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getPopularMovies(page: Int) = popularHandler(page)
        override suspend fun getTopRatedMovies(page: Int) = topRatedHandler(page)
        override suspend fun getUpcomingMovies(page: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getMoviesByGenre(genreId: Int, page: Int) = moviesByGenreHandler(genreId, page)
        override suspend fun discoverMovies(filter: MovieDiscoverFilter, page: Int) = discoverHandler(filter, page)
        override suspend fun searchMovie(query: String) = ResultData.Success(emptyList<Movie>())
        override suspend fun getRecommendationsForMovie(id: Int) = ResultData.Success(emptyList<Movie>())
        override suspend fun getMovieDetail(id: Int): ResultData<MovieDetail, String> =
            ResultData.ApiError("unused")
        override suspend fun getCastForMovie(id: Int) = ResultData.Success(emptyList<Cast>())
        override suspend fun getVideoForMovie(id: Int) = ResultData.Success(emptyList<Video>())
        override suspend fun getMovieGenres() = ResultData.Success(emptyList<Genre>())
    }
}