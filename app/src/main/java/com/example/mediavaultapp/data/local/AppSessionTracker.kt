package com.example.mediavaultapp.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks whether the current UI session started from a full app quit (cold process start
 * or Activity finish) versus normal in-app navigation / background-resume.
 *
 * The "Recently saved / watched" banner on Home is ONLY shown immediately after a full quit,
 * and disappears as soon as the user navigates, plays media, or dismisses it during the session.
 */
@Singleton
class AppSessionTracker @Inject constructor(
    @ApplicationContext context: Context
) {
    private val app = context
    private var prefs = context.getSharedPreferences("guest_session", Context.MODE_PRIVATE)

    fun switchUser(uid: String?) {
        prefs = app.getSharedPreferences("${PREFS_NAME}_${uid.orEmpty()}", Context.MODE_PRIVATE)
        _lastWatchedVaultId.value = prefs.getString(KEY_LAST_VAULT_ID, null)
        _lastInteractionWasWatch.value = prefs.getBoolean(KEY_WAS_WATCHED, false)
        _showResumeBanner.value = true
    }

    private var hasActiveUiSession: Boolean = false

    private val _showResumeBanner = MutableStateFlow(true)
    val showResumeBanner: StateFlow<Boolean> = _showResumeBanner.asStateFlow()

    private val _launchMaxTimestampMs = MutableStateFlow(System.currentTimeMillis())
    val launchMaxTimestampMs: StateFlow<Long> = _launchMaxTimestampMs.asStateFlow()

    private val _lastWatchedVaultId = MutableStateFlow(prefs.getString(KEY_LAST_VAULT_ID, null))
    val lastWatchedVaultId: StateFlow<String?> = _lastWatchedVaultId.asStateFlow()

    private val _lastInteractionWasWatch = MutableStateFlow(prefs.getBoolean(KEY_WAS_WATCHED, false))
    val lastInteractionWasWatch: StateFlow<Boolean> = _lastInteractionWasWatch.asStateFlow()

    fun onActivityCreated(isConfigurationChange: Boolean) {
        if (!isConfigurationChange && !hasActiveUiSession) {
            hasActiveUiSession = true
            _launchMaxTimestampMs.value = System.currentTimeMillis()
            _lastWatchedVaultId.value = prefs.getString(KEY_LAST_VAULT_ID, null)
            _lastInteractionWasWatch.value = prefs.getBoolean(KEY_WAS_WATCHED, false)
            _showResumeBanner.value = true
        } else {
            hasActiveUiSession = true
        }
    }

    fun onActivityFullyQuit() {
        hasActiveUiSession = false
    }

    fun consumeColdLaunchBanner() {
        if (_showResumeBanner.value) {
            _showResumeBanner.value = false
        }
    }

    fun recordWatchedMedia(vaultItemId: String?) {
        if (vaultItemId.isNullOrBlank()) return
        prefs.edit()
            .putString(KEY_LAST_VAULT_ID, vaultItemId)
            .putBoolean(KEY_WAS_WATCHED, true)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "mediavault_session_tracker"
        const val KEY_LAST_VAULT_ID = "last_vault_item_id"
        const val KEY_WAS_WATCHED = "last_was_watched"
    }
}
