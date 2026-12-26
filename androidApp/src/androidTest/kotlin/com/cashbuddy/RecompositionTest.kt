package com.cashbuddy

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cashbuddy.presentation.components.CustomNumpad
import com.cashbuddy.presentation.testing.TestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Focused recomposition count test verifying that unrelated sibling branches in the
 * Compose tree (specifically [CustomNumpad] alongside a merchant text input, mirroring
 * `AddTransactionScreen`) do not recompose when sibling state changes.
 */
@RunWith(AndroidJUnit4::class)
class RecompositionTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun test_CustomNumpad_DoesNotRecompose_WhenMerchantTextChanges() {
        var merchant by mutableStateOf("")
        var merchantRecompositions = 0
        var numpadRecompositions = 0

        composeTestRule.setContent {
            val onNumpadRecompose = remember<() -> Unit> { { numpadRecompositions++ } }
            MaterialTheme {
                Column {
                    OutlinedTextField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        modifier = Modifier.testTag(TestTags.ADD_TX_MERCHANT_INPUT)
                    )
                    MerchantCounterProbe(merchant) { merchantRecompositions++ }
                    IsolatedNumpad(onRecompose = onNumpadRecompose)
                }
            }
        }

        composeTestRule.waitForIdle()
        val initialNumpadCount = numpadRecompositions
        val initialMerchantCount = merchantRecompositions

        // Typing into the merchant field must only recompose the merchant branch
        composeTestRule.onNodeWithTag(TestTags.ADD_TX_MERCHANT_INPUT).performTextInput("Swiggy")
        composeTestRule.waitForIdle()

        assertTrue(
            "Expected merchant branch to recompose after typing",
            merchantRecompositions > initialMerchantCount
        )
        assertEquals(
            "CustomNumpad must skip recomposition when only merchant text changes",
            initialNumpadCount,
            numpadRecompositions
        )
    }

    @androidx.compose.runtime.Composable
    private fun MerchantCounterProbe(
        text: String,
        onRecompose: () -> Unit
    ) {
        SideEffect { onRecompose() }
        // Read `text` so this scope subscribes to merchant state changes
        if (text.isEmpty()) Unit
    }

    @androidx.compose.runtime.Composable
    private fun IsolatedNumpad(onRecompose: () -> Unit) {
        SideEffect { onRecompose() }
        CustomNumpad(
            onDigitClick = {},
            onDecimalClick = {},
            onBackspaceClick = {}
        )
    }
}
