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
        assertEquals("setting_title", TestTags.SETTING_TITLE)
        assertEquals("setting_section_language", TestTags.SETTING_SECTION_LANGUAGE)
        assertEquals("setting_language_item", TestTags.SETTING_LANGUAGE_ITEM)
        assertEquals("setting_language_sheet", TestTags.SETTING_LANGUAGE_SHEET)
        assertEquals("setting_language_option_vi", TestTags.settingLanguageOption("vi"))
        assertEquals("setting_language_option_en", TestTags.settingLanguageOption("en"))
        assertEquals("setting_theme_item", TestTags.SETTING_THEME_ITEM)
        assertEquals("setting_theme_sheet", TestTags.SETTING_THEME_SHEET)
        assertEquals("setting_theme_option_light", TestTags.settingThemeOption("light"))
        assertEquals("setting_theme_option_dark", TestTags.settingThemeOption("dark"))
        assertEquals("setting_theme_option_system", TestTags.settingThemeOption("system"))
        assertEquals("setting_section_general", TestTags.SETTING_SECTION_GENERAL)
        assertEquals("setting_feedback_item", TestTags.SETTING_FEEDBACK_ITEM)
        assertEquals("setting_app_version_item", TestTags.SETTING_APP_VERSION_ITEM)
        assertEquals("setting_tmdb_attribution_footer", TestTags.SETTING_TMDB_ATTRIBUTION_FOOTER)
        assertEquals("nav_tab_setting", TestTags.navTab("Setting"))
        assertEquals("nav_tab_saved", TestTags.navTab("Saved"))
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
        assertEquals("archive_saved_title", TestTags.ARCHIVE_SAVED_TITLE)
        assertEquals("archive_saved_empty_state", TestTags.ARCHIVE_SAVED_EMPTY_STATE)
        assertEquals("archive_unsave_sheet", TestTags.ARCHIVE_UNSAVE_SHEET)
        assertEquals("archive_unsave_confirm_button", TestTags.ARCHIVE_UNSAVE_CONFIRM_BUTTON)
        assertEquals("archive_unsave_cancel_button", TestTags.ARCHIVE_UNSAVE_CANCEL_BUTTON)
        assertEquals("home_error_state", TestTags.HOME_ERROR_STATE)
        assertEquals("home_empty_state", TestTags.HOME_EMPTY_STATE)
        assertEquals("home_retry_button", TestTags.HOME_RETRY_BUTTON)
        assertEquals("data_state_retry_button", TestTags.DATA_STATE_RETRY_BUTTON)
        assertEquals("movie_detail_youtube_popup", TestTags.MOVIE_DETAIL_YOUTUBE_POPUP)
        assertEquals("movie_detail_youtube_popup_confirm", TestTags.MOVIE_DETAIL_YOUTUBE_POPUP_CONFIRM)
        assertEquals("movie_detail_youtube_popup_dismiss", TestTags.MOVIE_DETAIL_YOUTUBE_POPUP_DISMISS)
        assertEquals(
            "movie_detail_review_other_languages_button",
            TestTags.MOVIE_DETAIL_REVIEW_OTHER_LANGUAGES_BUTTON
        )
        assertEquals("movie_detail_all_languages_popup", TestTags.MOVIE_DETAIL_ALL_LANGUAGES_POPUP)
        assertEquals(
            "movie_detail_all_languages_popup_confirm",
            TestTags.MOVIE_DETAIL_ALL_LANGUAGES_POPUP_CONFIRM
        )
        assertEquals(
            "movie_detail_all_languages_popup_dismiss",
            TestTags.MOVIE_DETAIL_ALL_LANGUAGES_POPUP_DISMISS
        )
        assertEquals("setting_review_language_item", TestTags.SETTING_REVIEW_LANGUAGE_ITEM)
        assertEquals("setting_review_language_sheet", TestTags.SETTING_REVIEW_LANGUAGE_SHEET)
        assertEquals(
            "setting_review_language_option_app_language",
            TestTags.settingReviewLanguageOption("app_language")
        )
        assertEquals(
            "setting_review_language_option_all_languages",
            TestTags.settingReviewLanguageOption("all_languages")
        )
    }
}