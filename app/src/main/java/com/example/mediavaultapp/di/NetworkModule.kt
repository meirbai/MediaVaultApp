package com.example.mediavaultapp.di

import com.example.mediavaultapp.data.remote.DropboxApi
import com.example.mediavaultapp.data.remote.MusicApi
import com.example.mediavaultapp.data.remote.YouTubeApi
import com.example.mediavaultapp.data.remote.YouTubeInnerTubeApi
import com.example.mediavaultapp.data.remote.YouTubeOEmbedApi
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun gson(): Gson = Gson()

    @Provides
    @Singleton
    fun okHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    @Named("itunes")
    fun itunesRetrofit(client: OkHttpClient, gson: Gson): Retrofit = Retrofit.Builder()
        .baseUrl("https://itunes.apple.com/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    @Provides
    @Singleton
    @Named("youtube")
    fun youtubeRetrofit(client: OkHttpClient, gson: Gson): Retrofit = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    @Provides
    @Singleton
    @Named("youtube_web")
    fun youtubeWebRetrofit(client: OkHttpClient, gson: Gson): Retrofit = Retrofit.Builder()
        .baseUrl("https://www.youtube.com/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    @Provides
    @Singleton
    @Named("dropbox")
    fun dropboxRetrofit(client: OkHttpClient, gson: Gson): Retrofit = Retrofit.Builder()
        .baseUrl("https://api.dropboxapi.com/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    @Provides
    @Singleton
    fun musicApi(@Named("itunes") retrofit: Retrofit): MusicApi =
        retrofit.create(MusicApi::class.java)

    @Provides
    @Singleton
    fun youTubeApi(@Named("youtube") retrofit: Retrofit): YouTubeApi =
        retrofit.create(YouTubeApi::class.java)

    @Provides
    @Singleton
    fun youTubeOEmbedApi(@Named("youtube_web") retrofit: Retrofit): YouTubeOEmbedApi =
        retrofit.create(YouTubeOEmbedApi::class.java)

    @Provides
    @Singleton
    fun youTubeInnerTubeApi(@Named("youtube_web") retrofit: Retrofit): YouTubeInnerTubeApi =
        retrofit.create(YouTubeInnerTubeApi::class.java)

    @Provides
    @Singleton
    fun dropboxApi(@Named("dropbox") retrofit: Retrofit): DropboxApi =
        retrofit.create(DropboxApi::class.java)
}
