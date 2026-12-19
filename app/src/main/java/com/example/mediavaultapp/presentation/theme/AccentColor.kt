package com.example.mediavaultapp.presentation.theme

import androidx.compose.ui.graphics.Color

enum class AccentColor(
    val label: String,
    val lightPrimary: Color,
    val lightContainer: Color,
    val darkPrimary: Color,
    val darkContainer: Color
) {
    PURPLE(
        label = "Electric Violet",
        lightPrimary = Color(0xFF6D28D9),
        lightContainer = Color(0xFFEDE9FE),
        darkPrimary = Color(0xFFA78BFA),
        darkContainer = Color(0xFF2E1A5E)
    ),
    BLUE(
        label = "Ocean Blue",
        lightPrimary = Color(0xFF2563EB),
        lightContainer = Color(0xFFDBEAFE),
        darkPrimary = Color(0xFF60A5FA),
        darkContainer = Color(0xFF172E5C)
    ),
    GREEN(
        label = "Emerald",
        lightPrimary = Color(0xFF059669),
        lightContainer = Color(0xFFD1FAE5),
        darkPrimary = Color(0xFF34D399),
        darkContainer = Color(0xFF0F3D2E)
    ),
    ORANGE(
        label = "Sunset Coral",
        lightPrimary = Color(0xFFEA580C),
        lightContainer = Color(0xFFFFEDD5),
        darkPrimary = Color(0xFFFB923C),
        darkContainer = Color(0xFF4A200D)
    );

    companion object {
        fun fromPreference(value: String?): AccentColor =
            entries.firstOrNull { it.name == value } ?: PURPLE
    }
}
