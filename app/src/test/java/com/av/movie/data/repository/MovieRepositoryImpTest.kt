package com.av.movie.data.repository

import com.av.movie.data.api.MovieApi
import com.av.movie.data.mapper.CastDTO2Cast
import com.av.movie.data.mapper.GenreDTO2Genre
import com.av.movie.data.mapper.MovieDetailDTO2Movie
import com.av.movie.data.mapper.MoviePreviewDTO2Movie
import com.av.movie.data.mapper.VideoDTO2Video
import com.av.movie.data.model.CastListDTO
import com.av.movie.data.model.GenreDTO
import com.av.movie.data.model.GenreItemDTO
import com.av.movie.data.model.MovieDetailDTO
import com.av.movie.data.model.MoviePreviewDTO
import com.av.movie.data.model.PagingDTO
import com.av.movie.data.model.ProductionCountry
import com.av.movie.data.model.ResultData
import com.av.movie.data.model.VideoListDTO
import com.av.movie.domain.model.AppLanguage
import com.av.movie.domain.model.MovieDiscoverFilter
import com.av.movie.domain.repository.LanguageRepository
import com.av.movie.domain.repository.MovieRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieRepositoryImpTest {

    @Test
    fun movieRepository_doesNotExposeMoviePreviewCacheMethod() {
        val methodNames = MovieRepository::class.java.declaredMethods.map { it.name }
        assertFalse(methodNames.contains("getMoviePreview"))
    }

    @Test
    fun movieRepositoryImp_hasNoInMemoryPreviewCacheFieldAndMapsListCallsDirectly() = runBlocking {
        val repository = createRepository()

        val hasPreviewCacheField = MovieRepositoryImp::class.java.declaredFields.any {
            it.name.contains("moviePreviews", ignoreCase = true)
        }
        assertFalse(hasPreviewCacheField)

        val popularResult = repository.getPopularMovies(page = 1)
        assertTrue(popularResult is ResultData.Success)
        assertEquals(listOf(42), (popularResult as ResultData.Success).data.map { it.id })
    }

    @Test
    fun getMovieDetail_mapsCountryFromProductionCountriesThenOriginCountry() = runBlocking {
        val repositoryWithProductionCountry = createRepository(
            detailDto = sampleDetailDto(
                productionCountries = listOf(ProductionCountry(iso31661 = "US", name = "United States of America")),
                originCountry = listOf("US"),
                originalLanguage = "en"
            )
        )
        val detail1 = (repositoryWithProductionCountry.getMovieDetail(1) as ResultData.Success).data
        assertEquals("United States of America", detail1.country)

        val repositoryWithOriginCountryFallback = createRepository(
            detailDto = sampleDetailDto(
                productionCountries = emptyList(),
                originCountry = listOf("KR"),
                originalLanguage = "ko"
            )
        )
        val detail2 = (repositoryWithOriginCountryFallback.getMovieDetail(1) as ResultData.Success).data
        assertEquals("KR", detail2.country)
    }

    @Test
    fun getMoviesByGenre_forwardsGenreIdAndPageAndMapsMoviePage() = runBlocking {
        var capturedGenreId: Int? = null
        var capturedPage: Int? = null
        var capturedLanguage: String? = null
        val repository = createRepository(
            moviesByGenreResponse = { genreId, page, language ->
                capturedGenreId = genreId
                capturedPage = page
                capturedLanguage = language
                ResultData.Success(samplePagingDto(page = page, totalPages = 5))
            }
        )

        val result = repository.getMoviesByGenre(genreId = 28, page = 2)

        assertEquals(28, capturedGenreId)
        assertEquals(2, capturedPage)
        assertEquals("vi", capturedLanguage)
        assertTrue(result is ResultData.Success)
        val moviePage = (result as ResultData.Success).data
        assertEquals(2, moviePage.page)
        assertEquals(5, moviePage.totalPages)
        assertEquals(listOf(42), moviePage.movies.map { it.id })
    }

    @Test
    fun getMoviesByGenre_propagatesApiError() = runBlocking {
        val repository = createRepository(
            moviesByGenreResponse = { _, _, _ ->
                ResultData.ApiError(body = "Server error")
            }
        )

        val result = repository.getMoviesByGenre(genreId = 28, page = 1)

        assertTrue(result is ResultData.ApiError)
        assertEquals("Server error", (result as ResultData.ApiError).body)
    }

    @Test
    fun discoverMovies_forwardsFilterParametersLanguageAndPageAndMapsMoviePage() = runBlocking {
        var capturedFilter: MovieDiscoverFilter? = null
        var capturedPage: Int? = null
        var capturedLanguage: String? = null
        val repository = createRepository(
            discoverMoviesResponse = { filter, page, language ->
                capturedFilter = filter
                capturedPage = page
                capturedLanguage = language
                ResultData.Success(samplePagingDto(page = page, totalPages = 4))
            }
        )

        val result = repository.discoverMovies(filter = MovieDiscoverFilter.ANIME_HOT, page = 2)

        assertEquals(MovieDiscoverFilter.ANIME_HOT, capturedFilter)
        assertEquals("16", capturedFilter?.withGenres)
        assertEquals("ja", capturedFilter?.withOriginalLanguage)
        assertEquals("210024", capturedFilter?.withKeywords)
        assertEquals("popularity.desc", capturedFilter?.sortBy)
        assertEquals(100, capturedFilter?.minVoteCount)
        assertEquals(6.5, capturedFilter?.minVoteAverage)
        assertEquals(2, capturedPage)
        assertEquals("vi", capturedLanguage)
        assertTrue(result is ResultData.Success)
        val moviePage = (result as ResultData.Success).data
        assertEquals(2, moviePage.page)
        assertEquals(4, moviePage.totalPages)
        assertEquals(listOf(42), moviePage.movies.map { it.id })
    }

    @Test
    fun discoverMovies_forwardsOriginCountryAndRegionalPresets() = runBlocking {
        val capturedFilters = mutableListOf<MovieDiscoverFilter>()
        val repository = createRepository(
            discoverMoviesResponse = { filter, page, _ ->
                capturedFilters += filter
                ResultData.Success(samplePagingDto(page = page, totalPages = 1))
            }
        )

        repository.discoverMovies(filter = MovieDiscoverFilter.VIETNAMESE_CINEMA, page = 1)
        repository.discoverMovies(filter = MovieDiscoverFilter.CHINESE_HISTORICAL, page = 1)
        repository.discoverMovies(filter = MovieDiscoverFilter.KOREAN_DRAMA, page = 1)

        assertEquals(
            listOf(
                MovieDiscoverFilter.VIETNAMESE_CINEMA,
                MovieDiscoverFilter.CHINESE_HISTORICAL,
                MovieDiscoverFilter.KOREAN_DRAMA
            ),
            capturedFilters
        )
        assertEquals("VN", capturedFilters[0].withOriginCountry)
        assertEquals(5, capturedFilters[0].minVoteCount)
        assertEquals("zh", capturedFilters[1].withOriginalLanguage)
        assertEquals("36", capturedFilters[1].withGenres)
        assertEquals(30, capturedFilters[1].minVoteCount)
        assertEquals("ko", capturedFilters[2].withOriginalLanguage)
        assertEquals("18|10751|10749|53", capturedFilters[2].withGenres)
        assertEquals(50, capturedFilters[2].minVoteCount)
    }

    @Test
    fun discoverMovies_propagatesApiError() = runBlocking {
        val repository = createRepository(
            discoverMoviesResponse = { _, _, _ ->
                ResultData.ApiError(body = "Discover error")
            }
        )

        val result = repository.discoverMovies(filter = MovieDiscoverFilter.ANIME_HOT, page = 1)

        assertTrue(result is ResultData.ApiError)
        assertEquals("Discover error", (result as ResultData.ApiError).body)
    }

    @Test
    fun localizedMovieEndpoints_forwardCurrentLanguageAndReactToLanguageChanges() = runBlocking {
        val languageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE)
        val capturedCalls = mutableListOf<Pair<String, String>>()
        val repository = createRepository(
            languageRepository = languageRepository,
            onCall = { endpoint, language -> capturedCalls += endpoint to language }
        )

        repository.getNowPlayingMovies(page = 1)
        repository.getPopularMovies(page = 1)
        repository.getTopRatedMovies(page = 1)
        repository.getUpcomingMovies(page = 1)
        repository.getMoviesByGenre(genreId = 28, page = 1)
        repository.discoverMovies(filter = MovieDiscoverFilter.ANIME_HOT, page = 1)
        repository.searchMovie(query = "Dune")
        repository.getRecommendationsForMovie(id = 10)
        repository.getMovieDetail(id = 10)
        repository.getVideoForMovie(id = 10)
        repository.getMovieGenres()

        assertEquals(
            listOf(
                "nowPlaying" to "vi",
                "popular" to "vi",
                "topRated" to "vi",
                "upcoming" to "vi",
                "byGenre" to "vi",
                "discover" to "vi",
                "search" to "vi",
                "recommendations" to "vi",
                "detail" to "vi",
                "videos" to "vi",
                "genres" to "vi"
            ),
            capturedCalls
        )

        capturedCalls.clear()
        languageRepository.setLanguage(AppLanguage.ENGLISH)

        repository.getNowPlayingMovies(page = 1)
        repository.getPopularMovies(page = 1)
        repository.getTopRatedMovies(page = 1)
        repository.getUpcomingMovies(page = 1)
        repository.getMoviesByGenre(genreId = 28, page = 1)
        repository.discoverMovies(filter = MovieDiscoverFilter.ANIME_HOT, page = 1)
        repository.searchMovie(query = "Dune")
        repository.getRecommendationsForMovie(id = 10)
        repository.getMovieDetail(id = 10)
        repository.getVideoForMovie(id = 10)
        repository.getMovieGenres()

        assertEquals(
            listOf(
                "nowPlaying" to "en",
                "popular" to "en",
                "topRated" to "en",
                "upcoming" to "en",
                "byGenre" to "en",
                "discover" to "en",
                "search" to "en",
                "recommendations" to "en",
                "detail" to "en",
                "videos" to "en",
                "genres" to "en"
            ),
            capturedCalls
        )
    }

    @Test
    fun getCastForMovie_doesNotPassLanguageParameter() = runBlocking {
        val getCastsMethod = MovieApi::class.java.declaredMethods.first { it.name == "getCasts" }
        // suspend fun getCasts(id: Int) compiles to (int, Continuation) -> 2 parameters
        assertEquals(2, getCastsMethod.parameterCount)

        var castCalledId: Int? = null
        val repository = createRepository(
            onCastCall = { id -> castCalledId = id }
        )

        val result = repository.getCastForMovie(id = 99)

        assertTrue(result is ResultData.Success)
        assertEquals(99, castCalledId)
    }

    private fun createRepository(
        detailDto: MovieDetailDTO = sampleDetailDto(),
        languageRepository: LanguageRepository = FakeLanguageRepository(AppLanguage.VIETNAMESE),
        onCall: (String, String) -> Unit = { _, _ -> },
        onCastCall: (Int) -> Unit = {},
        moviesByGenreResponse: suspend (Int, Int, String) -> ResultData<PagingDTO<MoviePreviewDTO>, String> = { _, page, _ ->
            ResultData.Success(samplePagingDto(page = page, totalPages = 1))
        },
        discoverMoviesResponse: suspend (MovieDiscoverFilter, Int, String) -> ResultData<PagingDTO<MoviePreviewDTO>, String> = { _, page, _ ->
            ResultData.Success(samplePagingDto(page = page, totalPages = 1))
        }
    ): MovieRepositoryImp {
        val fakeApi = object : MovieApi {
            override suspend fun getNowPlayingMovies(page: Int, language: String): ResultData<PagingDTO<MoviePreviewDTO>, String> {
                onCall("nowPlaying", language)
                return ResultData.Success(samplePagingDto())
            }

            override suspend fun getPopularMovies(page: Int, language: String): ResultData<PagingDTO<MoviePreviewDTO>, String> {
                onCall("popular", language)
                return ResultData.Success(samplePagingDto())
            }

            override suspend fun getTopRatedMovies(page: Int, language: String): ResultData<PagingDTO<MoviePreviewDTO>, String> {
                onCall("topRated", language)
                return ResultData.Success(samplePagingDto())
            }

            override suspend fun getUpcomingMovies(page: Int, language: String): ResultData<PagingDTO<MoviePreviewDTO>, String> {
                onCall("upcoming", language)
                return ResultData.Success(samplePagingDto())
            }

            override suspend fun getMoviesByGenre(
                genreId: Int,
                page: Int,
                language: String
            ): ResultData<PagingDTO<MoviePreviewDTO>, String> {
                onCall("byGenre", language)
                return moviesByGenreResponse(genreId, page, language)
            }

            override suspend fun discoverMovies(
                page: Int,
                language: String,
                withGenres: String?,
                withOriginalLanguage: String?,
                withOriginCountry: String?,
                withKeywords: String?,
                sortBy: String?,
                minVoteCount: Int?,
                minVoteAverage: Double?
            ): ResultData<PagingDTO<MoviePreviewDTO>, String> {
                onCall("discover", language)
                return discoverMoviesResponse(
                    MovieDiscoverFilter(
                        withGenres = withGenres,
                        withOriginalLanguage = withOriginalLanguage,
                        withOriginCountry = withOriginCountry,
                        withKeywords = withKeywords,
                        sortBy = sortBy,
                        minVoteCount = minVoteCount,
                        minVoteAverage = minVoteAverage
                    ),
                    page,
                    language
                )
            }

            override suspend fun searchMovie(query: String, language: String): ResultData<PagingDTO<MoviePreviewDTO>, String> {
                onCall("search", language)
                return ResultData.Success(samplePagingDto())
            }

            override suspend fun getRecommendations(id: Int, language: String): ResultData<PagingDTO<MoviePreviewDTO>, String> {
                onCall("recommendations", language)
                return ResultData.Success(samplePagingDto())
            }

            override suspend fun getDetail(id: Int, language: String): ResultData<MovieDetailDTO, String> {
                onCall("detail", language)
                return ResultData.Success(detailDto)
            }

            override suspend fun getCasts(id: Int): ResultData<CastListDTO, String> {
                onCastCall(id)
                return ResultData.Success(CastListDTO.DEFAULT)
            }

            override suspend fun getVideosForMovie(id: Int, language: String): ResultData<VideoListDTO, String> {
                onCall("videos", language)
                return ResultData.Success(VideoListDTO.DEFAULT)
            }

            override suspend fun getAllGenres(language: String): ResultData<GenreDTO, String> {
                onCall("genres", language)
                return ResultData.Success(GenreDTO(emptyList()))
            }
        }
        return MovieRepositoryImp(
            movieApi = fakeApi,
            moviePreviewMapper = MoviePreviewDTO2Movie(),
            movieDetailMapper = MovieDetailDTO2Movie(),
            castMapper = CastDTO2Cast(),
            videoMapper = VideoDTO2Video(),
            genreMapper = GenreDTO2Genre(),
            languageRepository = languageRepository
        )
    }

    private class FakeLanguageRepository(initial: AppLanguage) : LanguageRepository {
        private val _currentLanguage = MutableStateFlow(initial)
        override val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()
        override fun setLanguage(language: AppLanguage) {
            _currentLanguage.value = language
        }
    }

    private fun samplePagingDto(
        page: Int = 1,
        totalPages: Int = 1
    ) = PagingDTO(
        page = page,
        results = listOf(
            MoviePreviewDTO(
                id = 42,
                adult = false,
                backdropPath = "/backdrop.jpg",
                genreIds = listOf(28),
                originalLanguage = "en",
                originalTitle = "Sample Movie",
                overview = "Overview",
                popularity = 100.0,
                posterPath = "/poster.jpg",
                releaseDate = "2024-01-01",
                title = "Sample Movie",
                video = false,
                voteAverage = 8.4,
                voteCount = 200
            )
        ),
        totalPages = totalPages,
        totalResults = 1
    )

    private fun sampleDetailDto(
        productionCountries: List<ProductionCountry> = listOf(ProductionCountry("US", "United States")),
        originCountry: List<String> = listOf("US"),
        originalLanguage: String = "en"
    ) = MovieDetailDTO(
        adult = false,
        backdropPath = "/backdrop.jpg",
        budget = 0,
        genres = listOf(GenreItemDTO(28, "Action")),
        homepage = null,
        id = 1,
        imdbId = null,
        originCountry = originCountry,
        originalLanguage = originalLanguage,
        originalTitle = "Sample",
        overview = "Overview",
        popularity = 10.0,
        posterPath = "/poster.jpg",
        productionCompanies = emptyList(),
        productionCountries = productionCountries,
        releaseDate = "2024-01-01",
        revenue = 0,
        runtime = 120,
        spokenLanguages = emptyList(),
        status = "Released",
        tagline = null,
        title = "Sample",
        video = false,
        voteAverage = 8.5,
        voteCount = 100
    )
}
