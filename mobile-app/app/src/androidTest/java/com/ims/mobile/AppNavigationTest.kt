package com.ims.mobile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun testNavigationBetweenAllFiveTabs() {
        // Wait for compose tree
        composeTestRule.waitForIdle()

        // 1. Initial Home Screen is displayed
        composeTestRule.onNodeWithText("Home").assertIsDisplayed()

        // 2. Navigate to Inventory
        composeTestRule.onNodeWithText("Inventory").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Search by name, SKU, or category...").assertIsDisplayed()

        // 3. Navigate to Customers
        composeTestRule.onNodeWithText("Customers").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Customer Accounts").assertIsDisplayed()

        // 4. Navigate to Ledger
        composeTestRule.onNodeWithText("Ledger").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Receivable Ledger").assertIsDisplayed()

        // 5. Navigate to More
        composeTestRule.onNodeWithText("More").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Settings & Diagnostics").assertIsDisplayed()
        composeTestRule.onNodeWithText("Appearance & Theme").assertIsDisplayed()

        // 6. Navigate back to Home
        composeTestRule.onNodeWithText("Home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Home").assertIsDisplayed()
    }
}
