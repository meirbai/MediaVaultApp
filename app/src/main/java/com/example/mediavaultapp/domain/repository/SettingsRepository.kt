package com.example.mediavaultapp.domain.repository

import com.example.mediavaultapp.domain.model.SortOrder
import kotlinx.coroutines.flow.StateFlow

data class ThemeSettings(
    val darkMode: Boolean? = null,
    val accentName: String? = null,
    val sortOrder: SortOrder = SortOrder.NEWEST
)

interface SettingsRepository {
    val settings: StateFlow<ThemeSettings>
    fun setDarkMode(enabled: Boolean)
    fun setAccent(name: String)
    fun setSortOrder(order: SortOrder)
}
