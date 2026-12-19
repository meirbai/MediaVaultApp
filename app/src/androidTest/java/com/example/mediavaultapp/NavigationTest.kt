package com.example.mediavaultapp

import android.content.Context
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import com.example.mediavaultapp.presentation.theme.AccentColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun libraryDetailAndFavoritesShareTheApplicationRepository() {
        assertTrue(compose.activity.application is MediaVaultApp)
        compose.onNodeWithText("Music").performClick()
        waitForSongs()
        songRows()[0].performClick()
        waitForText("Add to favorites")
        compose.onNodeWithText("Add to favorites").performClick()
        compose.onNodeWithText("Remove from favorites").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Favorites").performClick()
        waitForSongs()
        songRows()[0].performClick()
        waitForText("Remove from favorites")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Music").performClick()
        waitForSongs()
        compose.onNodeWithContentDescription("Show favorites only").performClick()
        songRows()[0].assertIsDisplayed()
        songRows().assertCountEquals(1)
        compose.onNodeWithText("Search songs or artists").performTextInput("no matching song")
        songRows()[0].assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear search").performClick()
        songRows()[0].assertIsDisplayed()
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Remove from favorites").performClick()
        compose.onNodeWithText("No songs match these filters yet.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Hello, by7").assertIsDisplayed()
    }

    @Test
    fun homeLibraryCardRendersAndOpens() {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Library"))
        compose.onNodeWithText("Library").assertIsDisplayed().performClick()
        waitForSongs()
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("Daft Punk")
        field.performImeAction()
        val matchingRows = compose.onAllNodes(
            hasAnyDescendant(hasContentDescription("More options")) and
                hasText("Daft Punk", substring = true, ignoreCase = true)
        )
        compose.waitUntil(timeoutMillis = 30_000) { matchingRows.fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Library").assertIsDisplayed()
    }

    @Test
    fun colorSchemeUpdatesTheThemeAndSurvivesRecreation() {
        val prefs = compose.activity.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val original = AccentColor.fromPreference(prefs.getString("accent_color", null))
        val selected = if (original == AccentColor.BLUE) AccentColor.GREEN else AccentColor.BLUE
        compose.onNodeWithContentDescription("Profile").performClick()
        val originalColor = settingsColor()
        compose.onNodeWithText("Color Scheme").performClick()
        compose.onNodeWithText(selected.label).performClick()
        compose.onNodeWithText(selected.label).assertIsDisplayed()
        val selectedColor = settingsColor()
        assertNotEquals(originalColor, selectedColor)
        assertEquals(selected.name, prefs.getString("accent_color", null))

        compose.activityRule.scenario.recreate()
        compose.onNodeWithText(selected.label).assertIsDisplayed()
        assertEquals(selectedColor, settingsColor())
        compose.onNodeWithText("Dark Mode").performClick()
        compose.onNodeWithText(selected.label).assertIsDisplayed()
        assertNotEquals(selectedColor, settingsColor())
        compose.onNodeWithText("Dark Mode").performClick()

        compose.onNodeWithText("Color Scheme").performClick()
        compose.onNodeWithText(original.label).performClick()
    }

    private fun settingsColor(): androidx.compose.ui.graphics.Color {
        val pixels = compose.onNodeWithText("Color Scheme").captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 2]
    }

    @Test
    fun profileSettingsAndHomeNavigationDoNotCrash() {
        compose.onNodeWithContentDescription("Profile").performClick()
        compose.onNodeWithText("Dark Mode").performClick()
        compose.onNodeWithText("Dark Mode").performClick()
        compose.onNodeWithText("Import Settings").performClick()
        compose.onNodeWithText("Manual").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Manual").assertIsDisplayed()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Hello, by7").assertIsDisplayed()
    }

    private fun songRows() = compose.onAllNodes(
        hasClickAction() and hasAnyDescendant(hasContentDescription("More options"))
    )

    private fun waitForSongs() {
        compose.waitUntil(timeoutMillis = 30_000) { songRows().fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
