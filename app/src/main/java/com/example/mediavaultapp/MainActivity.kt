package com.example.mediavaultapp

import android.os.Bundle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.mediavaultapp.presentation.ImportPlaylistDialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediavaultapp.data.local.AppSessionTracker
import com.example.mediavaultapp.presentation.AppNavigation
import com.example.mediavaultapp.presentation.MainViewModel
import com.example.mediavaultapp.presentation.theme.AccentColor
import com.example.mediavaultapp.presentation.theme.AppTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var sessionTracker: AppSessionTracker

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        sessionTracker.onActivityCreated(isConfigurationChange = savedInstanceState != null)
        setContent {
            val viewModel: MainViewModel = hiltViewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val dark = state.themeSettings.darkMode ?: isSystemInDarkTheme()
            val accent = AccentColor.fromPreference(state.themeSettings.accentName)
            AppTheme(darkTheme = dark, accentColor = accent) {
                var incoming by rememberSaveable {
                    mutableStateOf(intent.dataString?.takeIf { it.startsWith("mediavault://playlist/") })
                }
                androidx.compose.runtime.key(state.currentUser?.uid) {
                    // Dispose global player and import models along with the signed-in navigation graph.
                    val owner = remember {
                        object : ViewModelStoreOwner, HasDefaultViewModelProviderFactory by this@MainActivity {
                            override val viewModelStore = ViewModelStore()
                        }
                    }
                    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
                    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                        AppNavigation(isSignedIn = state.currentUser != null, mainViewModel = viewModel)
                        if (state.currentUser != null) incoming?.let { link ->
                            ImportPlaylistDialog(link) { incoming = null }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            sessionTracker.onActivityFullyQuit()
        }
        super.onDestroy()
    }
}
