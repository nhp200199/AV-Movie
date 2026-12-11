package com.av.movie.data.model

import com.google.gson.annotations.SerializedName

data class PagingDTO<T>(
    val page: Int = 1,
    val results: List<T>? = null,
    @SerializedName("total_pages")
    val totalPages: Int = 1,
    @SerializedName("total_results")
    val totalResults: Int = 0,
)