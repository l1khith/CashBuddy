package com.cashbuddy

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cashbuddy.presentation.testing.TestTags
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationAndUiTest {
    private val activityRule = ActivityScenarioRule<MainActivity>(
        Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .putExtra("skip_permission_prompts", true)
    )

    val composeTestRule = AndroidComposeTestRule(
        activityRule = activityRule,
        activityProvider = { rule ->
            var activity: MainActivity? = null
            rule.scenario.onActivity { activity = it }
            activity ?: error("MainActivity was not available")
        }
    )

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(DetectLeaksAfterTestSuccess())
        .around(composeTestRule)

    @Test
    fun test_BottomNavigation_TabSwitching() {
        // 1. Verify Floating Pill navigation bar is present
        composeTestRule.onNodeWithTag(TestTags.NAV_HOME).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TestTags.NAV_STATS).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TestTags.NAV_HISTORY).assertIsDisplayed()

        // Click "Home" tab -> Verify Home screen is displayed
        composeTestRule.onNodeWithTag(TestTags.NAV_HOME).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasText("Recent Transactions", substring = true)).assertIsDisplayed()

        // Click "Stats" tab -> Verify Stats screen title is displayed
        composeTestRule.onNodeWithTag(TestTags.NAV_STATS).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasText("Analytics & Insights", substring = true)).assertIsDisplayed()

        // Click "History" tab -> Verify History screen title is displayed
        composeTestRule.onNodeWithTag(TestTags.NAV_HISTORY).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasText("Transactions", substring = true)).assertIsDisplayed()
    }

    @Test
    fun test_AddTransaction_SaveFlow() {
        // 1. Tap the "+" FAB
        composeTestRule.onNodeWithTag(TestTags.FAB_ADD_TX).performClick()
        composeTestRule.waitForIdle()

        // 2. Enter Amount "150" using custom numpad
        composeTestRule.onNodeWithTag(TestTags.addTxNumpadKey("1")).performClick()
        composeTestRule.onNodeWithTag(TestTags.addTxNumpadKey("5")).performClick()
        composeTestRule.onNodeWithTag(TestTags.addTxNumpadKey("0")).performClick()

        // 3. Enter Merchant "Swiggy" and close keyboard so Category row is tappable
        composeTestRule
            .onNodeWithTag(TestTags.ADD_TX_MERCHANT_INPUT)
            .performTextInput("Swiggy")
        Espresso.closeSoftKeyboard()
        composeTestRule.waitForIdle()

        // 4. Select Category "Food & Dining" (already selected by default or via picker sheet)
        val foodNodes = composeTestRule
            .onAllNodes(hasText("Food & Dining", substring = true))
            .fetchSemanticsNodes()
        if (foodNodes.isEmpty()) {
            composeTestRule.onNodeWithText("Category").performClick()
            composeTestRule.waitForIdle()
            val sheetFood = composeTestRule
                .onAllNodes(hasText("Food & Dining", substring = true))
                .fetchSemanticsNodes()
            if (sheetFood.isNotEmpty()) {
                composeTestRule.onAllNodes(hasText("Food & Dining", substring = true))[0].performClick()
            } else {
                Espresso.pressBack()
            }
        }

        // 5. Tap "Save"
        composeTestRule.onNodeWithTag(TestTags.ADD_TX_SAVE_BUTTON).performClick()
        composeTestRule.waitForIdle()

        // 6. Verify the app navigates back and the transaction "Swiggy" appears in the transaction list
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule
                .onAllNodes(hasText("Swiggy", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNode(hasText("Swiggy", substring = true)).assertIsDisplayed()
    }

    @Test
    fun test_SettingsScreen_ToggleHealthIcon() {
        // 1. Navigate to Settings
        composeTestRule.onNodeWithTag(TestTags.NAV_SETTINGS).performClick()
        composeTestRule.waitForIdle()

        // Verify Settings screen loaded
        composeTestRule.onAllNodes(hasText("Settings", substring = true))[0].assertIsDisplayed()

        // 2. Expand "Advanced" section where Diagnostics / Health Icon toggle lives
        composeTestRule
            .onNode(hasScrollAction())
            .performScrollToNode(hasText("Advanced", substring = true))
        composeTestRule.onNode(hasText("Advanced", substring = true)).performClick()
        composeTestRule.waitForIdle()

        // Toggle "Show Health Icon in Top Bar" ON
        composeTestRule
            .onNode(hasScrollAction())
            .performScrollToNode(hasText("Show Health Icon in Top Bar", substring = true))
        composeTestRule.onNodeWithText("Show Health Icon in Top Bar", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TestTags.SETTINGS_HEALTH_ICON_TOGGLE).performClick()
        composeTestRule.waitForIdle()

        // 3. Navigate back to Home
        composeTestRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        // 4. Verify the Health Shield icon is present in the Top Bar
        composeTestRule.onNodeWithTag(TestTags.TOP_BAR_HEALTH_SHIELD).assertIsDisplayed()
    }

    @Test
    fun test_AccountsHub_NavigationAndAddSheet() {
        composeTestRule.onNodeWithTag(TestTags.NAV_HOME).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasText("Your Banks & Accounts", substring = true)).assertIsDisplayed()
        composeTestRule.onNode(hasText("Manage", substring = true)).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Banks & Accounts").assertIsDisplayed()
        composeTestRule.onNodeWithTag(TestTags.ACCOUNTS_ADD_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Add Bank / Account").assertIsDisplayed()
        composeTestRule.onNodeWithTag(TestTags.ACCOUNTS_ADD_DIALOG_CANCEL).performClick()
        composeTestRule.waitForIdle()
    }
}
