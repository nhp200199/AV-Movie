package com.av.movie.domain.model

data class ReviewSource(
    val id: String,
    val title: String,
    val channelName: String,
    val youtubeUrl: String,
    val videoId: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Int = 0,
    val isEmbeddable: Boolean = true,
    val language: String = ""
)

enum class ReviewLanguageSectionType {
    APP_LANGUAGE,
    OTHER_LANGUAGE
}

data class ReviewSourceLanguageGroup(
    val sectionType: ReviewLanguageSectionType,
    val languageCode: String?,
    val sources: List<ReviewSource>
)

fun normalizeLanguageCode(raw: String): String {
    val trimmed = raw.trim().lowercase()
    if (trimmed.isEmpty()) return ""
    return trimmed.substringBefore('-').substringBefore('_')
}

fun ReviewSource.matchesLanguage(appLanguage: AppLanguage): Boolean {
    val normalized = normalizeLanguageCode(language)
    return normalized.isEmpty() || normalized == appLanguage.code
}

/**
 * Places in-app playable (embeddable) review sources first while preserving the relative
 * backend ranking within both playable and non-playable groups.
 */
fun List<ReviewSource>.prioritizePlayable(): List<ReviewSource> =
    sortedByDescending { it.isEmbeddable }