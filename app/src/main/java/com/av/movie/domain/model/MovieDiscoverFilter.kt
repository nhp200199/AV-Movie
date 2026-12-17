package com.av.movie.domain.model

data class MovieDiscoverFilter(
    val withGenres: String? = null,
    val withOriginalLanguage: String? = null,
    val withOriginCountry: String? = null,
    val withKeywords: String? = null,
    val sortBy: String? = null,
    val minVoteCount: Int? = null,
    val minVoteAverage: Double? = null
) {
    companion object {
        val ANIME_HOT = MovieDiscoverFilter(
            withGenres = "16",
            withOriginalLanguage = "ja",
            withKeywords = "210024",
            sortBy = "popularity.desc",
            minVoteCount = 100,
            minVoteAverage = 6.5
        )

        val VIETNAMESE_CINEMA = MovieDiscoverFilter(
            withOriginCountry = "VN",
            sortBy = "popularity.desc",
            minVoteCount = 5
        )

        val CHINESE_HISTORICAL = MovieDiscoverFilter(
            withGenres = "36",
            withOriginalLanguage = "zh",
            sortBy = "popularity.desc",
            minVoteCount = 30
        )

        val KOREAN_DRAMA = MovieDiscoverFilter(
            withGenres = "18|10751|10749|53",
            withOriginalLanguage = "ko",
            sortBy = "popularity.desc",
            minVoteCount = 50
        )
    }
}
