@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mediavaultapp.presentation.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediavaultapp.domain.model.MediaType
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.presentation.ContinueBanner

@Composable
fun HomeRoute(
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenAudiobooks: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenVault: () -> Unit,
    onPlayVaultVideo: (VaultItem) -> Unit = {},
    onPlayVaultAudio: (VaultItem) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navigateClean: (() -> Unit) -> Unit = { action ->
        viewModel.onConsumeResumeBanner()
        action()
    }
    HomeScreen(
        uiState = uiState,
        onOpenFavorites = { navigateClean(onOpenFavorites) },
        onOpenSettings = { navigateClean(onOpenSettings) },
        onOpenMusic = { navigateClean(onOpenMusic) },
        onOpenAudiobooks = { navigateClean(onOpenAudiobooks) },
        onOpenVideos = { navigateClean(onOpenVideos) },
        onOpenVault = { navigateClean(onOpenVault) },
        onDismissContinue = viewModel::onConsumeResumeBanner,
        onContinueClick = {
            val item = uiState.continueItem
            viewModel.onConsumeResumeBanner()
            when {
                item == null -> onOpenVideos()
                item.type == MediaType.VIDEO -> onPlayVaultVideo(item)
                else -> onPlayVaultAudio(item)
            }
        }
    )
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenAudiobooks: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenVault: () -> Unit,
    onDismissContinue: () -> Unit = {},
    onContinueClick: () -> Unit
) {
    Scaffold { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Welcome back", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(uiState.userName, style = MaterialTheme.typography.headlineMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        HeaderButton(Icons.Default.FavoriteBorder, "Favorite songs", onOpenFavorites)
                        Spacer(Modifier.width(8.dp))
                        HeaderButton(Icons.Default.Settings, "Settings", onOpenSettings)
                    }
                }
                uiState.continueItem?.let { recent ->
                    item {
                        ContinueBanner(
                            title = recent.title,
                            subtitle = uiState.continueSubtitle,
                            artworkUrl = recent.thumbnailUrl,
                            onDismiss = onDismissContinue,
                            onClick = onContinueClick
                        )
                    }
                }
                item {
                    Feature(
                        "YouTube", "Videos & playlists", Icons.Default.PlayArrow,
                        Color(0xFF211C49), Color(0xFFA08AFF), onOpenVideos
                    ) { Landscape() }
                }
                item {
                    Feature(
                        "Music Studio",
                        "YouTube Music & playlists",
                        Icons.Default.GraphicEq, Color(0xFF502134), Color(0xFFFF997A), onOpenMusic
                    ) { Vinyl() }
                }
                item {
                    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LibraryTile("Audiobooks", "Browse books", Icons.AutoMirrored.Filled.MenuBook,
                            Color(0xFFBCEBD9), onOpenAudiobooks, Modifier.weight(1f))
                        LibraryTile("My Vault", "${uiState.savedCount} items · ${uiState.downloadedCount} offline",
                            Icons.Default.VideoLibrary, Color(0xFFFFDC99), onOpenVault, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, modifier = Modifier.size(48.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(22.dp)) }
    }
}

@Composable
private fun Feature(
    title: String, subtitle: String, icon: ImageVector, base: Color, accent: Color,
    onClick: () -> Unit, artwork: @Composable () -> Unit
) {
    Surface(onClick = onClick, shape = RoundedCornerShape(26.dp), color = base, contentColor = Color.White) {
        Box(Modifier.fillMaxWidth().heightIn(min = 162.dp)) {
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(base, accent)))) {
                artwork()
            }
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                0f to base, .36f to base.copy(alpha = .88f), .78f to Color.Transparent
            )))
            Column(Modifier.fillMaxWidth(.73f).padding(20.dp)) {
                Surface(shape = CircleShape, color = accent, contentColor = base) {
                    Icon(icon, null, Modifier.padding(9.dp).size(22.dp))
                }
                Spacer(Modifier.height(20.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = .86f))
            }
        }
    }
}

@Composable
private fun Landscape() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val sun = Offset(.79f * w, .41f * h)
        drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFF2BA), Color(0xFFFF8871)), 0f, h * .65f),
            h * .28f, sun)
        fun ridge(color: Color, vararg points: Pair<Float, Float>) {
            val path = Path().apply {
                moveTo(0f, h)
                for ((x, y) in points) lineTo(w * x, h * y)
                lineTo(w, h)
                close()
            }
            drawPath(path, color)
        }
        ridge(Color(0xFF7856BC), .2f to .7f, .49f to .27f, .59f to .49f, .65f to .4f,
            .79f to .63f, .95f to .28f, 1f to .39f)
        ridge(Color(0xFF49368C), .2f to .62f, .53f to .4f, .68f to .69f, .74f to .62f,
            .8f to .73f, .94f to .51f, 1f to .42f)
        ridge(Color(0xFF211C49), .2f to .8f, .47f to .63f, .71f to .89f, .85f to .76f, 1f to .52f)
    }
}

@Composable
private fun Vinyl() {
    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(size.width * .87f, size.height * .61f)
        val radius = size.height * .56f
        val ink = Color(0xFF171422)
        val sheen = Color(0xFF645366)
        drawCircle(Brush.sweepGradient(listOf(ink, sheen, ink, ink, sheen, ink, ink), center), radius, center)
        repeat(23) {
            drawCircle(Color.White.copy(alpha = .14f), radius * (.42f + it * .025f), center,
                style = Stroke(.55.dp.toPx()))
        }
        drawCircle(Color(0xFFFF916D), radius * .365f, center)
        drawCircle(Color(0xFFFFD4A6), radius * .295f, center, style = Stroke(1.dp.toPx()))
        drawCircle(ink, radius * .055f, center)
    }
}

@Composable
private fun LibraryTile(
    title: String, subtitle: String, icon: ImageVector, tint: Color,
    onClick: () -> Unit, modifier: Modifier
) {
    Surface(onClick = onClick, modifier = modifier.then(Modifier.fillMaxHeight()),
        color = tint, contentColor = Color(0xFF22202C), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(16.dp)) {
            Icon(icon, null, Modifier.size(28.dp))
            Spacer(Modifier.height(22.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, fontSize = 19.sp)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}
