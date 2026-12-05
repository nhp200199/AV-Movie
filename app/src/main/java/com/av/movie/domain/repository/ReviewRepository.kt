package com.av.movie.domain.repository

import com.av.movie.data.model.ResultData
import com.av.movie.domain.model.ReviewSource

interface ReviewRepository {
    suspend fun getReviewSources(
        movieId: Int,
        movieTitle: String
    ): ResultData<List<ReviewSource>, String>
}