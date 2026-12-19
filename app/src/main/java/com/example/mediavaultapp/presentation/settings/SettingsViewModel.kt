package com.example.mediavaultapp.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.model.AuthUser
import com.example.mediavaultapp.domain.model.SortOrder
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.AuthRepository
import com.example.mediavaultapp.domain.repository.SettingsRepository
import com.example.mediavaultapp.domain.usecase.ObserveVaultItemsUseCase
import com.example.mediavaultapp.presentation.theme.AccentColor
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val user: AuthUser? = null,
    val darkMode: Boolean? = null,
    val accentColor: AccentColor = AccentColor.PURPLE,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val vaultItems: List<VaultItem> = emptyList(),
    val snackbarMessage: String? = null
)

private data class SettingsAsyncState(
    val snackbarMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    observeVaultItems: ObserveVaultItemsUseCase
) : ViewModel() {

    private val _async = MutableStateFlow(SettingsAsyncState())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        authRepository.currentUser,
        observeVaultItems(filterType = null, sortOrder = SortOrder.NEWEST, downloadedOnly = false),
        _async
    ) { settings, user, vaultList, asyncState ->
        SettingsUiState(
            user = user,
            darkMode = settings.darkMode,
            accentColor = AccentColor.fromPreference(settings.accentName),
            sortOrder = settings.sortOrder,
            vaultItems = vaultList,
            snackbarMessage = asyncState.snackbarMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onDarkModeChange(enabled: Boolean) {
        settingsRepository.setDarkMode(enabled)
    }

    fun onAccentColorChange(color: AccentColor) {
        settingsRepository.setAccent(color.name)
    }

    fun onToggleSortOrder() {
        val next = if (uiState.value.sortOrder == SortOrder.NEWEST) {
            SortOrder.TITLE_ASC
        } else {
            SortOrder.NEWEST
        }
        settingsRepository.setSortOrder(next)
    }

    fun onClearSnackbar() {
        _async.update { it.copy(snackbarMessage = null) }
    }

    fun onSignOut() {
        authRepository.signOut()
    }
}
