// NO-NETWORK
package com.cashbuddy.platform

/**
 * Platform abstraction for Google Play In-App Review (Play flavor only)
 * and direct store listing navigation from Settings.
 */
interface AppReviewLauncher {
    fun requestInAppReview()

    fun openStoreListing()
}
