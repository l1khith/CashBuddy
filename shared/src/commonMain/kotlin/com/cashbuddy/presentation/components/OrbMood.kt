// NO-NETWORK
package com.cashbuddy.presentation.components

/**
 * Facial mood expressions for the Gulla mascot across in-app CashBuddyOrb
 * and zero-asset Android notification icons.
 */
enum class OrbMood {
    /** Default calm pill eyes (and subtle flat bar at >= 36.dp). */
    NEUTRAL,

    /** Smiling upward arc + slightly lifted eyes (added / confirmed / caught up). */
    HAPPY,

    /** Downward frown arc + slightly drooped eyes (discarded / rejected / error). */
    SAD,

    /** Asymmetric curious eyes + tilted mouth (review prompt / anomaly / daily wrap / disconnected). */
    DOUBTFUL
}
