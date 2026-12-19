package com.example.mediavaultapp.presentation

import android.net.Uri

internal object Routes {
    const val FAVORITES = "favorites"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val LIBRARY = "library"
    const val MUSIC = "music"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val DETAIL = "detail/{songId}"
    const val VIDEOS = "videos"
    const val VIDEO_PLAYER = "video_player/{videoId}"
    const val CHANNEL = "channel/{channelId}?channelName={channelName}"
    const val AUDIOBOOKS = "audiobooks"
    const val VAULT = "vault"
    const val VAULT_DETAIL = "vault/{itemId}"

    fun detail(id: Long) = "detail/$id"
    fun playlistDetail(playlistId: String) = "playlist/${Uri.encode(playlistId)}"
    fun videoPlayer(videoId: String) = "video_player/${Uri.encode(videoId)}"
    fun channel(channelId: String, channelName: String = "") =
        "channel/${Uri.encode(channelId)}?channelName=${Uri.encode(channelName)}"
    fun vaultDetail(id: String) = "vault/${Uri.encode(id)}"
}
