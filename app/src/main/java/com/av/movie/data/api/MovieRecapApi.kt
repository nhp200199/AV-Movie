package com.av.movie.data.api

import com.av.movie.data.model.MovieRecapResponseDTO
import com.av.movie.data.model.ResolveMovieRecapRequestDTO
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface MovieRecapApi {
    @GET("rest/v1/rpc/get_movie_recap")
    suspend fun getMovieRecap(
        @Query("p_tmdb_id") tmdbId: Int
    ): Response<MovieRecapResponseDTO>

    @POST("functions/v1/resolve-movie-recap")
    suspend fun resolveMovieRecap(
        @Body request: ResolveMovieRecapRequestDTO
    ): Response<MovieRecapResponseDTO>
}