package com.example.varylife.network

import com.example.varylife.models.FeedResponse
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.Call

interface ApiService {

    @GET("feed/")
    fun getFeed(
        @Query("count") count: Int,
        @Query("accept_video_clip") acceptVideoClip: Boolean
    ): Call<FeedResponse>
}
