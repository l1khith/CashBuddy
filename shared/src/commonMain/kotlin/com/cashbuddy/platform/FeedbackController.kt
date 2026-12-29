// NO-NETWORK
package com.cashbuddy.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Cross-platform tactile feedback channel for money-critical actions.
 * - [tap]: light mechanical tick for navigation/chip selection
 * - [confirm]: crisp positive confirmation (Save, Confirm, numpad digit)
 * - [reject]: distinct error/destructive cue (Discard, Delete)
 */
interface FeedbackController {
    fun tap()

    fun confirm()

    fun reject()
}

private object NoOpFeedbackController : FeedbackController {
    override fun tap() = Unit

    override fun confirm() = Unit

    override fun reject() = Unit
}

val LocalFeedbackController = staticCompositionLocalOf<FeedbackController> { NoOpFeedbackController }

@Composable
expect fun rememberFeedbackController(): FeedbackController
