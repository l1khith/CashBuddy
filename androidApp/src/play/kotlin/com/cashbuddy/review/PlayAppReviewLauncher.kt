// NO-NETWORK
package com.cashbuddy.review

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.core.net.toUri
import com.cashbuddy.platform.AppReviewLauncher
import com.google.android.play.core.review.ReviewManagerFactory
import java.lang.ref.WeakReference

/**
 * Play-flavor launcher for Google Play In-App Review and direct Play Store listing intents.
 * Tracks the currently resumed Activity via lifecycle callbacks so callers in KMP ViewModels
 * never hold an Activity reference.
 */
class PlayAppReviewLauncher(
    private val application: Application
) : AppReviewLauncher {
    private var currentActivity: WeakReference<Activity>? = null

    init {
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                currentActivity = WeakReference(activity)
            }

            override fun onActivityPaused(activity: Activity) {
                if (currentActivity?.get() === activity) {
                    currentActivity = null
                }
            }

            override fun onActivityCreated(
                activity: Activity,
                savedInstanceState: Bundle?
            ) = Unit

            override fun onActivityStarted(activity: Activity) = Unit

            override fun onActivityStopped(activity: Activity) = Unit

            override fun onActivitySaveInstanceState(
                activity: Activity,
                outState: Bundle
            ) = Unit

            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    override fun requestInAppReview() {
        val activity = currentActivity?.get() ?: return
        if (activity.isFinishing || activity.isDestroyed) return

        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { task ->
                if (!task.isSuccessful) return@addOnCompleteListener
                val resumed = currentActivity?.get() ?: return@addOnCompleteListener
                if (resumed.isFinishing || resumed.isDestroyed) return@addOnCompleteListener
                runCatching {
                    manager.launchReviewFlow(resumed, task.result)
                }
            }
        }
    }

    override fun openStoreListing() {
        val pkg = application.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, "market://details?id=$pkg".toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            application.startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                "https://play.google.com/store/apps/details?id=$pkg".toUri()
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { application.startActivity(webIntent) }
        }
    }
}
