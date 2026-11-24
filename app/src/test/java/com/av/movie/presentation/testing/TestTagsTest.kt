package com.av.movie.presentation.testing

import org.junit.Assert.assertEquals
import org.junit.Test

class TestTagsTest {

    @Test
    fun dynamicTags_formatExpectedIdentifiers() {
        assertEquals("nav_tab_home", TestTags.navTab("Home"))
        assertEquals("home_section_top_rated", TestTags.homeSection("TOP_RATED"))
        assertEquals("home_see_all_popular", TestTags.homeSeeAll("POPULAR"))
        assertEquals("movie_item_558449", TestTags.movieItem(558449))
        assertEquals("movie_detail_genre_chip_sci_fi", TestTags.movieDetailGenreChip("Sci-Fi"))
        assertEquals("movie_detail_tab_more_like_this", TestTags.movieDetailTab("MORE_LIKE_THIS"))
        assertEquals("movie_detail_about_item_country", TestTags.movieDetailAboutItem("Country"))
        assertEquals("movie_detail_video_item_abc123", TestTags.movieDetailVideoItem("abc123"))
        assertEquals("movie_detail_cast_item_42", TestTags.movieDetailCastItem(42))
    }
}