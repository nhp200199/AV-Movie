package com.av.movie.data.model

import com.google.gson.annotations.SerializedName

data class MovieDetailDTO(
    @SerializedName("adult")
    val adult: Boolean? = false,
    @SerializedName("backdrop_path")
    val backdropPath: String? = null,
//    @SerializedName("belongs_to_collection")
//    val belongsToCollection: Any? = null, // Can be null or an object, using Any? for simplicity
    @SerializedName("budget")
    val budget: Int? = 0,
    @SerializedName("genres")
    val genres: List<GenreItemDTO>? = null,
    @SerializedName("homepage")
    val homepage: String? = null,
    @SerializedName("id")
    val id: Int = 0,
    @SerializedName("imdb_id")
    val imdbId: String? = null,
    @SerializedName("origin_country")
    val originCountry: List<String>? = null,
    @SerializedName("original_language")
    val originalLanguage: String? = null,
    @SerializedName("original_title")
    val originalTitle: String? = null,
    @SerializedName("overview")
    val overview: String? = null,
    @SerializedName("popularity")
    val popularity: Double? = 0.0,
    @SerializedName("poster_path")
    val posterPath: String? = null,
    @SerializedName("production_companies")
    val productionCompanies: List<ProductionCompany>? = null,
    @SerializedName("production_countries")
    val productionCountries: List<ProductionCountry>? = null,
    @SerializedName("release_date")
    val releaseDate: String? = null,
    @SerializedName("revenue")
    val revenue: Long? = 0L,
    @SerializedName("runtime")
    val runtime: Int? = 0,
    @SerializedName("spoken_languages")
    val spokenLanguages: List<SpokenLanguage>? = listOf(),
    @SerializedName("status")
    val status: String? = "",
    @SerializedName("tagline")
    val tagline: String? = null,
    @SerializedName("title")
    val title: String? = null,
    @SerializedName("video")
    val video: Boolean? = false,
    @SerializedName("vote_average")
    val voteAverage: Double? = 0.0,
    @SerializedName("vote_count")
    val voteCount: Int? = 0
)

data class ProductionCompany(
    @SerializedName("id")
    val id: Int = 0,
    @SerializedName("logo_path") val logoPath: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("origin_country") val originCountry: String? = null
)

data class ProductionCountry(
    @SerializedName("iso_3166_1") val iso31661: String? = null,
    @SerializedName("name")
    val name: String? = null
)

data class SpokenLanguage(
    @SerializedName("english_name") val englishName: String? = null,
    @SerializedName("iso_639_1") val iso6391: String? = null,
    @SerializedName("name")
    val name: String? = null
)