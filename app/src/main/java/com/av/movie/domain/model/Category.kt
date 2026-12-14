package com.av.movie.domain.model

enum class Category(
    val categoryName: String,
    val discoverFilter: MovieDiscoverFilter? = null
) {
    POPULAR("Popular Movies"),
    TOP_RATED("Top rated"),
    ANIME_HOT("Anime Hot", MovieDiscoverFilter.ANIME_HOT),
    VIETNAMESE_CINEMA("Vietnamese Cinema", MovieDiscoverFilter.VIETNAMESE_CINEMA),
    CHINESE_HISTORICAL("Chinese Historical", MovieDiscoverFilter.CHINESE_HISTORICAL),
    KOREAN_DRAMA("Korean Drama", MovieDiscoverFilter.KOREAN_DRAMA);

    companion object {
        val discoverCategories: List<Category> = entries.filter { it.discoverFilter != null }
    }
}