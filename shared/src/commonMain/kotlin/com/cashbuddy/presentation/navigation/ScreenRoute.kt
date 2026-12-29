package com.cashbuddy.presentation.navigation

import kotlinx.serialization.Serializable

sealed interface ScreenRoute {
    @Serializable
    data object Home : ScreenRoute

    @Serializable
    data class Transactions(
        val initialCategoryId: Long? = null,
        val initialType: String? = null,
        val initialPeriod: String? = null,
        val initialStartMillis: Long? = null,
        val initialEndMillis: Long? = null,
        val initialAccountId: Long? = null
    ) : ScreenRoute

    @Serializable
    data object Accounts : ScreenRoute

    @Serializable
    data class TransactionDetail(
        val transactionId: Long
    ) : ScreenRoute

    @Serializable
    data object ReviewInbox : ScreenRoute

    @Serializable
    data object Stats : ScreenRoute

    @Serializable
    data object Budgets : ScreenRoute

    @Serializable
    data class BudgetDrilldown(
        val category: String,
        val period: String
    ) : ScreenRoute

    @Serializable
    data object Settings : ScreenRoute

    @Serializable
    data class AddTransaction(
        val prefilledId: Long? = null,
        val prefilledUtr: String? = null
    ) : ScreenRoute

    @Serializable
    data object PersonalizationDashboard : ScreenRoute

    @Serializable
    data object ManageCategories : ScreenRoute

    @Serializable
    data object DataView : ScreenRoute

    @Serializable
    data object DebugLog : ScreenRoute

    @Serializable
    data object Onboarding : ScreenRoute
}
