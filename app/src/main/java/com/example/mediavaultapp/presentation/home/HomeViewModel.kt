package com.example.mediavaultapp.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.data.local.AppSessionTracker
import com.example.mediavaultapp.domain.model.DownloadStatus
import com.example.mediavaultapp.domain.model.VaultItem
import com.example.mediavaultapp.domain.repository.AuthRepository
import com.example.mediavaultapp.domain.repository.VaultRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val userName: String = "MediaVault",
    val continueItem: VaultItem? = null,
    val continueSubtitle: String = "Recently saved",
    val savedCount: Int = 0,
    val downloadedCount: Int = 0,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    authRepository: AuthRepository,
    vaultRepository: VaultRepository,
    private val sessionTracker: AppSessionTracker
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        authRepository.currentUser,
        vaultRepository.observeItems(),
        sessionTracker.showResumeBanner,
        combine(
            sessionTracker.lastWatchedVaultId,
            sessionTracker.lastInteractionWasWatch,
            sessionTracker.launchMaxTimestampMs
        ) { id, wasWatch, launchTs -> Triple(id, wasWatch, launchTs) }
    ) { user, items, showBanner, (lastId, wasWatched, launchTs) ->
        val preExistingItems = items.filter { item ->
            item.updatedAtMillis == 0L || item.updatedAtMillis <= launchTs + 2_000L
        }
        val matchedWatched = if (!lastId.isNullOrBlank()) {
            preExistingItems.firstOrNull { it.id == lastId }
        } else null

        val resumeCandidate = if (showBanner) {
            matchedWatched ?: preExistingItems.firstOrNull()
        } else {
            null
        }

        val labelPrefix = if (matchedWatched != null && wasWatched) {
            "Recently watched"
        } else {
            "Recently saved"
        }

        HomeUiState(
            userName = user?.displayName ?: "MediaVault",
            continueItem = resumeCandidate,
            continueSubtitle = resumeCandidate?.let { "$labelPrefix · ${it.type.label}" } ?: labelPrefix,
            savedCount = items.size,
            downloadedCount = items.count { it.downloadStatus == DownloadStatus.DOWNLOADED },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun onConsumeResumeBanner() {
        sessionTracker.consumeColdLaunchBanner()
    }
}
