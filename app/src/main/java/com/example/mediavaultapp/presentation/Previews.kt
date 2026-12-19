package com.example.mediavaultapp.presentation

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.rememberNavController
import com.example.mediavaultapp.R
import com.example.mediavaultapp.presentation.detail.DetailScreen
import com.example.mediavaultapp.presentation.detail.DetailUiState
import com.example.mediavaultapp.presentation.home.HomeScreen
import com.example.mediavaultapp.presentation.home.HomeUiState
import com.example.mediavaultapp.presentation.list.LibraryScreen
import com.example.mediavaultapp.presentation.list.LibraryUiState
import com.example.mediavaultapp.presentation.list.SongLoadState
import com.example.mediavaultapp.presentation.settings.SettingsScreen
import com.example.mediavaultapp.presentation.settings.SettingsUiState
import com.example.mediavaultapp.presentation.theme.AppTheme
import com.example.mediavaultapp.presentation.theme.Dimens
import com.example.mediavaultapp.presentation.theme.Spacing

private const val DARK = Configuration.UI_MODE_NIGHT_YES

private val previewContentState = LibraryUiState(
    load = SongLoadState.Success(mockSongs),
    visibleSongs = mockSongs,
    favoriteIds = setOf(1, 4)
)

@Composable
private fun LibraryPreviewHost(state: LibraryUiState, dark: Boolean = false) {
    AppTheme(darkTheme = dark) {
        LibraryScreen(
            uiState = state,
            onBack = { },
            onSearchChange = { },
            onSearchSubmit = { },
            onGenreSelected = { },
            onFavoritesOnlyChange = { },
            onToggleFavorite = { },
            onSongClick = { },
            onRetry = { }
        )
    }
}

// ----- Library: the four states -----
@Preview(showBackground = true, name = "Library - loading")
@Composable
fun LibraryLoadingPreview() { LibraryPreviewHost(LibraryUiState()) }

@Preview(showBackground = true, name = "Library - content")
@Composable
fun LibraryContentPreview() { LibraryPreviewHost(previewContentState) }

@Preview(showBackground = true, uiMode = DARK, name = "Library - content (dark)")
@Composable
fun LibraryContentDarkPreview() { LibraryPreviewHost(previewContentState, dark = true) }

@Preview(showBackground = true, name = "Library - empty")
@Composable
fun LibraryEmptyPreview() {
    LibraryPreviewHost(previewContentState.copy(visibleSongs = emptyList(), searchQuery = "zzz"))
}

@Preview(showBackground = true, name = "Library - error")
@Composable
fun LibraryErrorPreview() {
    LibraryPreviewHost(
        LibraryUiState(load = SongLoadState.Error("Could not reach the server. Check your connection."))
    )
}

// ----- Detail -----
@Preview(showBackground = true, name = "Detail - content")
@Composable
fun DetailContentPreview() {
    AppTheme {
        DetailScreen(
            uiState = DetailUiState(isLoading = false, song = mockSongs[5], isFavorite = true),
            onBack = { },
            onToggleFavorite = { }
        )
    }
}

@Preview(showBackground = true, uiMode = DARK, name = "Detail - loading (dark)")
@Composable
fun DetailLoadingDarkPreview() {
    AppTheme(darkTheme = true) { DetailScreen(DetailUiState(), onBack = { }, onToggleFavorite = { }) }
}

@Preview(showBackground = true, name = "Detail - not found")
@Composable
fun DetailNotFoundPreview() {
    AppTheme { DetailScreen(DetailUiState(isLoading = false), onBack = { }, onToggleFavorite = { }) }
}

// ----- Other screens -----
@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    AppTheme {
        HomeScreen(
            uiState = HomeUiState(userName = "Alex", savedCount = 4, downloadedCount = 2),
            onOpenFavorites = {},
            onOpenSettings = {},
            onOpenMusic = {},
            onOpenAudiobooks = {},
            onOpenVideos = {},
            onOpenVault = {},
            onContinueClick = {}
        )
    }
}

@Preview(showBackground = true, uiMode = DARK)
@Composable
fun HomeScreenDarkPreview() {
    AppTheme(darkTheme = true) {
        HomeScreen(
            uiState = HomeUiState(userName = "Alex", savedCount = 4, downloadedCount = 2),
            onOpenFavorites = {},
            onOpenSettings = {},
            onOpenMusic = {},
            onOpenAudiobooks = {},
            onOpenVideos = {},
            onOpenVault = {},
            onContinueClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    AppTheme {
        SettingsScreen(
            uiState = SettingsUiState(),
            effectiveDarkTheme = false,
            onBack = {},
            onDarkThemeChange = {},
            onAccentColorChange = {},
            onToggleSortOrder = {},
            onSignOut = {}
        )
    }
}

@Preview(showBackground = true, uiMode = DARK)
@Composable
fun SettingsScreenDarkPreview() {
    AppTheme(darkTheme = true) {
        SettingsScreen(
            uiState = SettingsUiState(),
            effectiveDarkTheme = true,
            onBack = {},
            onDarkThemeChange = {},
            onAccentColorChange = {},
            onToggleSortOrder = {},
            onSignOut = {}
        )
    }
}

// ----- Components -----
@Preview(showBackground = true)
@Composable
fun AppTopBarPreview() { AppTheme { AppTopBar(title = "Song library", onBack = { }) } }

@Preview(showBackground = true)
@Composable
fun BottomNavBarPreview() { AppTheme { BottomNavBar(rememberNavController()) } }

@Preview(showBackground = true)
@Composable
fun CoverArtPreview() { AppTheme { CoverArt(size = Dimens.listIcon, contentDescription = "Cover") } }

@Preview(showBackground = true)
@Composable
fun CategoryCardPreview() {
    AppTheme {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            CategoryCard("Music", R.drawable.abbeyroad_placeholder, { }, Modifier.fillMaxWidth(), subtitle = "Discover and play")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                CategoryCard("Books", R.drawable.abbeyroad_placeholder, { }, Modifier.weight(1f))
                CategoryCard("Podcasts", R.drawable.abbeyroad_placeholder, { }, Modifier.weight(1f))
            }
        }
    }
}

@Preview(showBackground = true, uiMode = DARK)
@Composable
fun CategoryCardDarkPreview() {
    AppTheme(darkTheme = true) {
        Box(Modifier.padding(Spacing.medium)) {
            CategoryCard("Video", R.drawable.abbeyroad_placeholder, { }, Modifier.fillMaxWidth(), subtitle = "Across all platforms")
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ContinueBannerPreview() {
    AppTheme { Box(Modifier.padding(Spacing.medium)) { ContinueBanner("100 Pilots Fight For A Private Jet") } }
}

@Preview(showBackground = true)
@Composable
fun SongRowPreview() {
    AppTheme {
        Column {
            SongRow(mockSongs[0], isFavorite = true, onToggleFavorite = { }, onClick = { })
            SongRow(mockSongs[5], isFavorite = false, onToggleFavorite = { }, onClick = { })
        }
    }
}

@Preview(showBackground = true, uiMode = DARK)
@Composable
fun SongRowDarkPreview() {
    AppTheme(darkTheme = true) { SongRow(mockSongs[5], isFavorite = true, onToggleFavorite = { }, onClick = { }) }
}

@Preview(showBackground = true)
@Composable
fun GenreChipPreview() {
    AppTheme {
        Row(Modifier.padding(Spacing.medium), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            GenreChip("Pop", selected = true, onClick = { })
            GenreChip("Rock", selected = false, onClick = { })
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SearchFieldPreview() { AppTheme { SearchField(query = "abbey", onQueryChange = { }) } }

@Preview(showBackground = true)
@Composable
fun EmptyStatePreview() { AppTheme { EmptyState("No music yet! :(") } }

@Preview(showBackground = true)
@Composable
fun ErrorStatePreview() { AppTheme { ErrorState("Could not reach the server.", onRetry = { }) } }
