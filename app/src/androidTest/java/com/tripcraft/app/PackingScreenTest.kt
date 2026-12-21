package com.tripcraft.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tripcraft.app.features.packing.PackingScreen
import com.tripcraft.app.ui.theme.TripCraftTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PackingScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testPackingScreenDisplaysHeaderAndForm() {
        composeTestRule.setContent {
            TripCraftTheme {
                PackingScreen(tripId = 1)
            }
        }

        composeTestRule.onNodeWithText("Packing List").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add Item to Pack").assertIsDisplayed()
        composeTestRule.onNodeWithText("+ Add Item").assertIsDisplayed()
        composeTestRule.onNodeWithText("Filter Category").assertIsDisplayed()
    }
}
