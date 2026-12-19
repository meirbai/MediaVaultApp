package com.example.mediavaultapp.domain.model

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val genre: String,
    val releaseYear: Int? = null,
    val artworkUrl: String? = null,
    val previewUrl: String? = null
)
