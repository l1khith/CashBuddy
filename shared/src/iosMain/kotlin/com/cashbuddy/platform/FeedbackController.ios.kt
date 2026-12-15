// NO-NETWORK
package com.cashbuddy.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType

private class IosFeedbackController : FeedbackController {
    private val impact = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight)
    private val notification = UINotificationFeedbackGenerator()

    override fun tap() {
        impact.impactOccurred()
    }

    override fun confirm() {
        notification.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)
    }

    override fun reject() {
        notification.notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeError)
    }
}

@Composable
actual fun rememberFeedbackController(): FeedbackController = remember { IosFeedbackController() }
