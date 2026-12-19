package com.example.mediavaultapp.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.data.local.AppSessionTracker
import com.example.mediavaultapp.domain.model.AuthUser
import com.example.mediavaultapp.domain.repository.AuthRepository
import com.example.mediavaultapp.domain.repository.SettingsRepository
import com.example.mediavaultapp.domain.repository.ThemeSettings
import com.example.mediavaultapp.domain.repository.VaultRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val themeSettings: ThemeSettings = ThemeSettings(),
    val currentUser: AuthUser? = null,
    val isAuthResolved: Boolean = false
)

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    authRepository: AuthRepository,
    private val vaultRepository: javax.inject.Provider<VaultRepository>,
    private val library: com.example.mediavaultapp.data.LibrarySync,
    private val player: com.example.mediavaultapp.domain.repository.PlayerRepository,
    private val sessionTracker: AppSessionTracker
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = combine(
        settingsRepository.settings,
        authRepository.currentUser
    ) { settings, user ->
        MainUiState(
            themeSettings = settings,
            currentUser = user,
            isAuthResolved = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(
            themeSettings = settingsRepository.settings.value,
            currentUser = authRepository.getCurrentUserSnapshot(),
            isAuthResolved = true
        )
    )

    init {
        viewModelScope.launch {
            authRepository.currentUser
                .distinctUntilChanged { old, new -> old?.uid == new?.uid }
                .collectLatest { user ->
                    sessionTracker.switchUser(user?.uid)
                    if (user == null) player.dismissPlayer()
                    else kotlinx.coroutines.supervisorScope {
                        launch { vaultRepository.get().syncFromCloud() }
                        launch { library.run(user.uid) }
                    }
                }
        }
    }

    fun onVisitedNonHomeScreen() {
        sessionTracker.consumeColdLaunchBanner()
    }
}
