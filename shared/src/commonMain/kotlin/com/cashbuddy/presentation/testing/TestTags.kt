// NO-NETWORK
package com.cashbuddy.presentation.testing

/**
 * Centralized automation IDs (`Modifier.testTag`) shared by Compose UI code,
 * `androidApp/src/androidTest` Compose tests, UiAutomator, and Macrobenchmark.
 *
 * Keep accessibility `contentDescription` intact on every tagged node — these IDs
 * exist only to decouple tests from copy/layout changes and eliminate ambiguous selectors
 * (such as `isToggleable()` or bare digit text).
 */
object TestTags {
    // Top bar & bottom navigation
    const val NAV_HOME = "nav_home"
    const val NAV_STATS = "nav_stats"
    const val NAV_HISTORY = "nav_history"
    const val NAV_SETTINGS = "nav_settings"
    const val TOP_BAR_HEALTH_SHIELD = "top_bar_health_shield"
    const val FAB_ADD_TX = "fab_add_tx"

    // Add Transaction
    const val ADD_TX_MERCHANT_INPUT = "add_tx_merchant_input"
    const val ADD_TX_SAVE_BUTTON = "add_tx_save_button"

    fun addTxNumpadKey(key: String): String =
        when (key) {
            "." -> "add_tx_numpad_decimal"
            "⌫" -> "add_tx_numpad_backspace"
            else -> "add_tx_numpad_$key"
        }

    // Settings
    const val SETTINGS_HEALTH_ICON_TOGGLE = "settings_health_icon_toggle"

    // Accounts
    const val ACCOUNTS_ADD_BUTTON = "accounts_add_button"
    const val ACCOUNTS_ADD_DIALOG_CANCEL = "accounts_add_dialog_cancel"

    // Review Inbox
    fun reviewCardConfirm(txId: Long): String = "review_confirm_$txId"

    fun reviewCardReject(txId: Long): String = "review_reject_$txId"

    fun reviewCardEdit(txId: Long): String = "review_edit_$txId"
}
