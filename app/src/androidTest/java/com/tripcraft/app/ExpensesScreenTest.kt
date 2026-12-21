package com.tripcraft.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tripcraft.app.features.expenses.ExpensesScreen
import com.tripcraft.app.ui.theme.TripCraftTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpensesScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testExpensesScreenDisplaysTitleAndEditBudgetButton() {
        composeTestRule.setContent {
            TripCraftTheme {
                ExpensesScreen(tripId = 1)
            }
        }

        composeTestRule.onNodeWithText("Budget & Expenses").assertIsDisplayed()
        composeTestRule.onNodeWithText("Edit Budget").assertIsDisplayed()
        composeTestRule.onNodeWithText("+ Add Expense").assertIsDisplayed()
    }

    @Test
    fun testClickingEditBudgetOpensDialog() {
        composeTestRule.setContent {
            TripCraftTheme {
                ExpensesScreen(tripId = 1)
            }
        }

        composeTestRule.onNodeWithText("Edit Budget").performClick()
        composeTestRule.onNodeWithText("Set Trip Budget").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save Budget").assertIsDisplayed()
    }
}
