package com.av.movie.domain.analytics

object AnalyticsScreenNames {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val SEARCH = "search"
    const val CATEGORY_DETAIL = "category_detail"
    const val MOVIE_DETAIL = "movie_detail"
    const val VIDEO_PLAYER = "video_player"
    const val ARCHIVE = "archive"
    const val SETTING = "setting"
}

object AnalyticsMovieSources {
    const val HOME_CAROUSEL = "home_carousel"
    const val HOME_POPULAR = "home_popular"
    const val HOME_TOP_RATED = "home_top_rated"
    const val HOME_ANIME_HOT = "home_anime_hot"
    const val HOME_VIETNAMESE_CINEMA = "home_vietnamese_cinema"
    const val HOME_CHINESE_HISTORICAL = "home_chinese_historical"
    const val HOME_KOREAN_DRAMA = "home_korean_drama"
    const val CATEGORY_DETAIL = "category_detail"
    const val SEARCH_RESULT = "search_result"
    const val MORE_LIKE_THIS = "more_like_this"
    const val ARCHIVE_SAVED = "archive_saved"
    const val EXPLORE_HISTORY = "explore_history"
}

object AnalyticsUserProperties {
    const val APP_LANGUAGE = "app_language"
    const val THEME_MODE = "theme_mode"
}

sealed interface AnalyticsEvent {
    val name: String
    val params: Map<String, Any>

    data class AppOpen(
        val language: String,
        val themeMode: String
    ) : AnalyticsEvent {
        override val name: String = "app_open"
        override val params: Map<String, Any> = mapOf(
            "language" to language,
            "theme_mode" to themeMode
        )
    }

    data class ScreenView(
        val screenName: String
    ) : AnalyticsEvent {
        override val name: String = "screen_view"
        override val params: Map<String, Any> = mapOf(
            "screen_name" to screenName
        )
    }

    data class MovieCardClick(
        val movieId: Int,
        val source: String
    ) : AnalyticsEvent {
        override val name: String = "movie_card_click"
        override val params: Map<String, Any> = mapOf(
            "movie_id" to movieId.toLong(),
            "source" to source
        )
    }

    data class HomeGenreClick(
        val genreId: Int,
        val genreName: String
    ) : AnalyticsEvent {
        override val name: String = "home_genre_click"
        override val params: Map<String, Any> = mapOf(
            "genre_id" to genreId.toLong(),
            "genre_name" to genreName
        )
    }

    data class HomeSeeAllClick(
        val category: String
    ) : AnalyticsEvent {
        override val name: String = "home_see_all_click"
        override val params: Map<String, Any> = mapOf(
            "category" to category
        )
    }

    data class SearchSubmitted(
        val query: String,
        val resultCount: Int,
        val fromRecent: Boolean
    ) : AnalyticsEvent {
        override val name: String = "search_submitted"
        override val params: Map<String, Any> = mapOf(
            "query" to query,
            "result_count" to resultCount.toLong(),
            "from_recent" to fromRecent
        )
    }

    data class SearchFilterApplied(
        val hasGenre: Boolean,
        val hasYear: Boolean,
        val hasLanguage: Boolean,
        val hasMinRating: Boolean,
        val sortBy: String
    ) : AnalyticsEvent {
        override val name: String = "search_filter_applied"
        override val params: Map<String, Any> = mapOf(
            "has_genre" to hasGenre,
            "has_year" to hasYear,
            "has_language" to hasLanguage,
            "has_min_rating" to hasMinRating,
            "sort_by" to sortBy
        )
    }

    data class MovieDetailTabSelected(
        val movieId: Int,
        val tab: String
    ) : AnalyticsEvent {
        override val name: String = "movie_detail_tab_selected"
        override val params: Map<String, Any> = mapOf(
            "movie_id" to movieId.toLong(),
            "tab" to tab
        )
    }

    data class MovieSaveToggled(
        val movieId: Int,
        val isSaved: Boolean,
        val source: String
    ) : AnalyticsEvent {
        override val name: String = "movie_save_toggled"
        override val params: Map<String, Any> = mapOf(
            "movie_id" to movieId.toLong(),
            "is_saved" to isSaved,
            "source" to source
        )
    }

    data class ReviewSourceSwitched(
        val movieId: Int,
        val channelName: String,
        val isEmbeddable: Boolean,
        val position: Int
    ) : AnalyticsEvent {
        override val name: String = "review_source_switched"
        override val params: Map<String, Any> = mapOf(
            "movie_id" to movieId.toLong(),
            "channel_name" to channelName,
            "is_embeddable" to isEmbeddable,
            "position" to position.toLong()
        )
    }

    data class ReviewSourcesEmpty(
        val movieId: Int,
        val movieTitle: String
    ) : AnalyticsEvent {
        override val name: String = "review_sources_empty"
        override val params: Map<String, Any> = mapOf(
            "movie_id" to movieId.toLong(),
            "movie_title" to movieTitle
        )
    }

    data class YouTubePopupAction(
        val movieId: Int,
        val videoId: String,
        val action: String
    ) : AnalyticsEvent {
        override val name: String = "youtube_popup_action"
        override val params: Map<String, Any> = mapOf(
            "movie_id" to movieId.toLong(),
            "video_id" to videoId,
            "action" to action
        )
    }

    data class VideoPlayStarted(
        val movieId: Int,
        val videoId: String,
        val contentType: String,
        val entrySource: String,
        val isResume: Boolean
    ) : AnalyticsEvent {
        override val name: String = "video_play_started"
        override val params: Map<String, Any> = mapOf(
            "movie_id" to movieId.toLong(),
            "video_id" to videoId,
            "content_type" to contentType,
            "entry_source" to entrySource,
            "is_resume" to isResume
        )
    }

    data class VideoWatchSession(
        val movieId: Int,
        val videoId: String,
        val contentType: String,
        val watchedSeconds: Long,
        val durationSeconds: Long,
        val isCompleted: Boolean
    ) : AnalyticsEvent {
        override val name: String = "video_watch_session"
        override val params: Map<String, Any> = mapOf(
            "movie_id" to movieId.toLong(),
            "video_id" to videoId,
            "content_type" to contentType,
            "watched_seconds" to watchedSeconds,
            "duration_seconds" to durationSeconds,
            "is_completed" to isCompleted
        )
    }

    data class VideoPlayError(
        val movieId: Int,
        val videoId: String,
        val errorCode: String
    ) : AnalyticsEvent {
        override val name: String = "video_play_error"
        override val params: Map<String, Any> = mapOf(
            "movie_id" to movieId.toLong(),
            "video_id" to videoId,
            "error_code" to errorCode
        )
    }

    data class SettingChanged(
        val settingKey: String,
        val newValue: String
    ) : AnalyticsEvent {
        override val name: String = "setting_changed"
        override val params: Map<String, Any> = mapOf(
            "setting_key" to settingKey,
            "new_value" to newValue
        )
    }
}