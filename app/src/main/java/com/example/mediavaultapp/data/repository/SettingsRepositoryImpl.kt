package com.example.mediavaultapp.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.mediavaultapp.domain.model.SortOrder
import com.example.mediavaultapp.domain.repository.SettingsRepository
import com.example.mediavaultapp.domain.repository.ThemeSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "mediavault_settings")

class SettingsRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val auth: com.example.mediavaultapp.domain.repository.AuthRepository,
    private val firestore: com.google.firebase.firestore.FirebaseFirestore
) : SettingsRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val settings: StateFlow<ThemeSettings> = context.settingsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .combine(auth.currentUser) { prefs, user ->
            val uid = user?.uid.orEmpty()
            ThemeSettings(
                darkMode = prefs[dark(uid)],
                accentName = prefs[accent(uid)],
                sortOrder = SortOrder.fromName(prefs[sort(uid)])
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, ThemeSettings())

    private fun document(uid: String) = firestore.collection("users").document(uid)
        .collection("preferences").document("appearance")

    init {
        scope.launch {
            auth.currentUser.collect { user ->
                val uid = user?.uid ?: return@collect
                runCatching {
                    val remote = document(uid).get().await()
                    context.settingsDataStore.edit { prefs ->
                        remote.getBoolean("dark")?.let { prefs[dark(uid)] = it }
                        remote.getString("accent")?.let { prefs[accent(uid)] = it }
                        remote.getString("sort")?.let { prefs[sort(uid)] = it }
                    }
                }.onFailure { android.util.Log.w("Settings", "Using local preferences", it) }
            }
        }
    }

    private fun <T : Any> save(key: (String) -> Preferences.Key<T>, field: String, value: T) {
        val uid = auth.getCurrentUserSnapshot()?.uid ?: return
        scope.launch {
            context.settingsDataStore.edit { it[key(uid)] = value }
            document(uid).set(mapOf(field to value), com.google.firebase.firestore.SetOptions.merge())
                .addOnFailureListener { android.util.Log.w("Settings", "Preferences sync failed", it) }
        }
    }

    override fun setDarkMode(enabled: Boolean) = save(::dark, "dark", enabled)
    override fun setAccent(name: String) = save(::accent, "accent", name)
    override fun setSortOrder(order: SortOrder) = save(::sort, "sort", order.name)

    private fun dark(uid: String) = booleanPreferencesKey("dark_theme_$uid")
    private fun accent(uid: String) = stringPreferencesKey("accent_color_$uid")
    private fun sort(uid: String) = stringPreferencesKey("sort_order_$uid")
}
