package com.av.movie.presentation.testing

object TestTags {
    // Main & Bottom Navigation
    const val MAIN_BOTTOM_BAR = "main_bottom_bar"
    fun navTab(name: String) = "nav_tab_${normalize(name)}"

    // Home Screen
    const val HOME_SCREEN = "home_screen"
    const val HOME_CAROUSEL = "home_carousel"
    const val HOME_CATEGORIES_GRID = "home_categories_grid"
    const val HOME_ERROR_STATE = "home_error_state"
    const val HOME_EMPTY_STATE = "home_empty_state"
    const val HOME_RETRY_BUTTON = "home_retry_button"
    fun homeCategoryItem(genreId: Int) = "home_category_item_$genreId"
    fun homeSection(categoryKey: String) = "home_section_${normalize(categoryKey)}"
    fun homeSeeAll(categoryKey: String) = "home_see_all_${normalize(categoryKey)}"

    // Shared State & Movie Components
    const val DATA_STATE_RETRY_BUTTON = "data_state_retry_button"
    fun movieItem(movieId: Int) = "movie_item_$movieId"
    const val MOVIE_RATING_BADGE = "movie_rating_badge"

    // Category / Genre Detail Screen
    const val CATEGORY_DETAIL_SCREEN = "category_detail_screen"
    const val CATEGORY_DETAIL_TITLE = "category_detail_title"
    const val CATEGORY_DETAIL_BACK_BUTTON = "category_detail_back_button"
    const val CATEGORY_DETAIL_GRID = "category_detail_grid"
    const val CATEGORY_DETAIL_RETRY_BUTTON = "category_detail_retry_button"
    const val CATEGORY_DETAIL_EMPTY_STATE = "category_detail_empty_state"

    // Movie Detail Screen
    const val MOVIE_DETAIL_SCREEN = "movie_detail_screen"
    const val MOVIE_DETAIL_POSTER = "movie_detail_poster"
    const val MOVIE_DETAIL_RATING_CHIP = "movie_detail_rating_chip"
    const val MOVIE_DETAIL_TITLE = "movie_detail_title"
    const val MOVIE_DETAIL_GENRES = "movie_detail_genres"
    fun movieDetailGenreChip(name: String) = "movie_detail_genre_chip_${normalize(name)}"
    const val MOVIE_ACTION_WATCH_NOW_BUTTON = "movie_action_watch_now_button"
    const val MOVIE_ACTION_FAVORITE_BUTTON = "movie_action_favorite_button"
    const val MOVIE_DETAIL_OVERVIEW = "movie_detail_overview"
    const val MOVIE_DETAIL_TAB_ROW = "movie_detail_tab_row"
    fun movieDetailTab(tabKey: String) = "movie_detail_tab_${normalize(tabKey)}"
    const val MOVIE_DETAIL_PAGER = "movie_detail_pager"
    const val MOVIE_DETAIL_VIDEOS_LIST = "movie_detail_videos_list"
    fun movieDetailVideoItem(videoId: String) = "movie_detail_video_item_$videoId"
    const val MOVIE_DETAIL_MORE_LIKE_THIS_GRID = "movie_detail_more_like_this_grid"
    const val MOVIE_DETAIL_ABOUT_GRID = "movie_detail_about_grid"
    fun movieDetailAboutItem(title: String) = "movie_detail_about_item_${normalize(title)}"
    const val MOVIE_DETAIL_CASTS_TITLE = "movie_detail_casts_title"
    const val MOVIE_DETAIL_CASTS_LIST = "movie_detail_casts_list"
    fun movieDetailCastItem(castId: Int) = "movie_detail_cast_item_$castId"
    const val MOVIE_DETAIL_REVIEW_SECTION = "movie_detail_review_section"
    const val MOVIE_DETAIL_CHANGE_REVIEW_SOURCE_BUTTON = "movie_detail_change_review_source_button"
    const val MOVIE_DETAIL_REVIEW_PICKER_SHEET = "movie_detail_review_picker_sheet"
    const val MOVIE_DETAIL_YOUTUBE_POPUP = "movie_detail_youtube_popup"
    const val MOVIE_DETAIL_YOUTUBE_POPUP_CONFIRM = "movie_detail_youtube_popup_confirm"
    const val MOVIE_DETAIL_YOUTUBE_POPUP_DISMISS = "movie_detail_youtube_popup_dismiss"
    const val MOVIE_DETAIL_REVIEW_OTHER_LANGUAGES_BUTTON = "movie_detail_review_other_languages_button"
    const val MOVIE_DETAIL_ALL_LANGUAGES_POPUP = "movie_detail_all_languages_popup"
    const val MOVIE_DETAIL_ALL_LANGUAGES_POPUP_CONFIRM = "movie_detail_all_languages_popup_confirm"
    const val MOVIE_DETAIL_ALL_LANGUAGES_POPUP_DISMISS = "movie_detail_all_languages_popup_dismiss"
    fun movieDetailReviewSourceItem(sourceId: String) =
        "movie_detail_review_source_item_${normalize(sourceId)}"

    // Video Player Screen
    const val VIDEO_PLAYER_SCREEN = "video_player_screen"
    const val VIDEO_PLAYER_BACK_BUTTON = "video_player_back_button"
    const val VIDEO_PLAYER_RETRY_BUTTON = "video_player_retry_button"
    const val VIDEO_PLAYER_OPEN_YOUTUBE_BUTTON = "video_player_open_youtube_button"

    // Setting Screen
    const val SETTING_SCREEN = "setting_screen"
    const val SETTING_TITLE = "setting_title"
    const val SETTING_SECTION_LANGUAGE = "setting_section_language"
    const val SETTING_LANGUAGE_ITEM = "setting_language_item"
    const val SETTING_LANGUAGE_SHEET = "setting_language_sheet"
    fun settingLanguageOption(code: String) = "setting_language_option_${normalize(code)}"
    const val SETTING_REVIEW_LANGUAGE_ITEM = "setting_review_language_item"
    const val SETTING_REVIEW_LANGUAGE_SHEET = "setting_review_language_sheet"
    fun settingReviewLanguageOption(code: String) = "setting_review_language_option_${normalize(code)}"
    const val SETTING_THEME_ITEM = "setting_theme_item"
    const val SETTING_THEME_SHEET = "setting_theme_sheet"
    fun settingThemeOption(code: String) = "setting_theme_option_${normalize(code)}"
    const val SETTING_SECTION_GENERAL = "setting_section_general"
    const val SETTING_FEEDBACK_ITEM = "setting_feedback_item"
    const val SETTING_APP_VERSION_ITEM = "setting_app_version_item"
    const val SETTING_TMDB_ATTRIBUTION_FOOTER = "setting_tmdb_attribution_footer"

    // Explore Screen
    const val EXPLORE_SCREEN = "explore_screen"
    const val EXPLORE_SEARCH_BAR = "explore_search_bar"
    const val EXPLORE_SEARCHED_MOVIES_SECTION = "explore_searched_movies_section"
    const val EXPLORE_SEARCHED_MOVIES_TITLE = "explore_searched_movies_title"
    const val EXPLORE_SEARCHED_MOVIES_LIST = "explore_searched_movies_list"
    fun exploreSearchedMovieItem(movieId: Int) = "explore_searched_movie_item_$movieId"

    // Archive (Saved) Screen
    const val ARCHIVE_SCREEN = "archive_screen"
    const val ARCHIVE_CONTINUE_WATCHING_SECTION = "archive_continue_watching_section"
    const val ARCHIVE_CONTINUE_WATCHING_TITLE = "archive_continue_watching_title"
    const val ARCHIVE_CONTINUE_WATCHING_LIST = "archive_continue_watching_list"
    fun archiveContinueWatchingItem(movieId: Int) = "archive_continue_watching_item_$movieId"
    fun archiveContinueWatchingProgress(movieId: Int) =
        "archive_continue_watching_progress_$movieId"
    const val ARCHIVE_SAVED_TITLE = "archive_saved_title"
    const val ARCHIVE_SAVED_GRID = "archive_saved_grid"
    const val ARCHIVE_SAVED_EMPTY_STATE = "archive_saved_empty_state"
    const val ARCHIVE_UNSAVE_SHEET = "archive_unsave_sheet"
    const val ARCHIVE_UNSAVE_CONFIRM_BUTTON = "archive_unsave_confirm_button"
    const val ARCHIVE_UNSAVE_CANCEL_BUTTON = "archive_unsave_cancel_button"

    private fun normalize(value: String): String =
        value.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
}