package com.example.mediavaultapp.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface MusicApi {
    @GET("search?entity=song&limit=25")
    suspend fun search(@Query("term") term: String): SearchResponse

    @GET("lookup")
    suspend fun lookup(@Query("id") id: Long): SearchResponse

    @GET("search?entity=audiobook&limit=25")
    suspend fun searchAudiobooks(@Query("term") term: String): AudiobookSearchResponse

    @GET("search?entity=musicVideo&limit=25")
    suspend fun searchMusicVideos(@Query("term") term: String): MusicVideoSearchResponse
}
