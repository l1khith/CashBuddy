// NO-NETWORK
package com.cashbuddy.review

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.cashbuddy.platform.AppReviewLauncher

/**
 * F-Droid flavor implementation: In-App Review is a strict no-op (no Play Services dependency),
 * while manual store link opens the public listing URL if requested.
 */
class FdroidAppReviewLauncher(
    private val context: Context
) : AppReviewLauncher {

    override fun requestInAppReview() = Unit

    override fun openStoreListing() {
        val pkg = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(webIntent) }
        }
    }
}
