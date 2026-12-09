package com.av.movie.presentation.testing

import org.junit.Assert.assertEquals
import org.junit.Test

class TestTagsTest {

    @Test
    fun dynamicTags_formatExpectedIdentifiers() {
        assertEquals("nav_tab_home", TestTags.navTab("Home"))
        assertEquals("home_section_top_rated", TestTags.homeSection("TOP_RATED"))
        assertEquals("home_see_all_popular", TestTags.homeSeeAll("POPULAR"))
        assertEquals("home_category_item_28", TestTags.homeCategoryItem(28))
        assertEquals("movie_item_558449", TestTags.movieItem(558449))
        assertEquals("movie_detail_genre_chip_sci_fi", TestTags.movieDetailGenreChip("Sci-Fi"))
        assertEquals("movie_detail_tab_more_like_this", TestTags.movieDetailTab("MORE_LIKE_THIS"))
        assertEquals("movie_detail_about_item_country", TestTags.movieDetailAboutItem("Country"))
        assertEquals("movie_detail_video_item_abc123", TestTags.movieDetailVideoItem("abc123"))
        assertEquals("movie_detail_cast_item_42", TestTags.movieDetailCastItem(42))
        assertEquals(
            "movie_detail_review_source_item_review_558449_1",
            TestTags.movieDetailReviewSourceItem("review_558449_1")
        )
        assertEquals("movie_detail_review_section", TestTags.MOVIE_DETAIL_REVIEW_SECTION)
        assertEquals(
            "movie_detail_change_review_source_button",
            TestTags.MOVIE_DETAIL_CHANGE_REVIEW_SOURCE_BUTTON
        )
        assertEquals("movie_detail_review_picker_sheet", TestTags.MOVIE_DETAIL_REVIEW_PICKER_SHEET)
        assertEquals("video_player_screen", TestTags.VIDEO_PLAYER_SCREEN)
        assertEquals("video_player_back_button", TestTags.VIDEO_PLAYER_BACK_BUTTON)
        assertEquals("setting_screen", TestTags.SETTING_SCREEN)
        assertEquals("setting_language_spinner", TestTags.SETTING_LANGUAGE_SPINNER)
        assertEquals("setting_language_option_vi", TestTags.settingLanguageOption("vi"))
        assertEquals("setting_language_option_en", TestTags.settingLanguageOption("en"))
        assertEquals("nav_tab_setting", TestTags.navTab("Setting"))
        assertEquals("explore_screen", TestTags.EXPLORE_SCREEN)
        assertEquals("explore_search_bar", TestTags.EXPLORE_SEARCH_BAR)
        assertEquals("explore_searched_movies_section", TestTags.EXPLORE_SEARCHED_MOVIES_SECTION)
        assertEquals("explore_searched_movies_title", TestTags.EXPLORE_SEARCHED_MOVIES_TITLE)
        assertEquals("explore_searched_movies_list", TestTags.EXPLORE_SEARCHED_MOVIES_LIST)
        assertEquals("explore_searched_movie_item_550", TestTags.exploreSearchedMovieItem(550))
        assertEquals("archive_screen", TestTags.ARCHIVE_SCREEN)
        assertEquals("archive_continue_watching_section", TestTags.ARCHIVE_CONTINUE_WATCHING_SECTION)
        assertEquals("archive_continue_watching_title", TestTags.ARCHIVE_CONTINUE_WATCHING_TITLE)
        assertEquals("archive_continue_watching_list", TestTags.ARCHIVE_CONTINUE_WATCHING_LIST)
        assertEquals("archive_continue_watching_item_550", TestTags.archiveContinueWatchingItem(550))
        assertEquals(
            "archive_continue_watching_progress_550",
            TestTags.archiveContinueWatchingProgress(550)
        )
    }
}