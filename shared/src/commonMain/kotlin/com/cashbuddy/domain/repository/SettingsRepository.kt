package com.cashbuddy.domain.repository

import com.cashbuddy.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun getSettings(): Flow<UserSettings>

    suspend fun updateSettings(settings: UserSettings)

    fun getNotificationEnabled(): Flow<Boolean>

    suspend fun setNotificationEnabled(enabled: Boolean)

    fun getAutoConfirmThreshold(): Flow<Double>

    suspend fun setAutoConfirmThreshold(threshold: Double)

    fun getMinConfidenceThreshold(): Flow<Float>

    suspend fun setMinConfidenceThreshold(confidence: Float)

    fun getBiometricEnabled(): Flow<Boolean>

    suspend fun setBiometricEnabled(enabled: Boolean)

    suspend fun setDeveloperMode(enabled: Boolean)

    fun getDebugLogEnabled(): Flow<Boolean>

    suspend fun setDebugLogEnabled(enabled: Boolean)

    suspend fun setPreferredCurrency(currencyCode: String)

    fun getIgnoredPackages(): Flow<List<String>>

    suspend fun isPackageIgnored(packageName: String): Boolean

    suspend fun addIgnoredPackage(packageName: String)

    suspend fun removeIgnoredPackage(packageName: String)

    fun getSmartNotificationsEnabled(): Flow<Boolean>

    suspend fun setSmartNotificationsEnabled(enabled: Boolean)

    suspend fun setCustomAppName(name: String)

    fun getCustomAppSubtitle(): Flow<String>

    suspend fun setCustomAppSubtitle(subtitle: String)

    fun getShowAppLogo(): Flow<Boolean>

    suspend fun setShowAppLogo(show: Boolean)

    suspend fun setNavOrder(order: String)

    suspend fun setShowHealthInTopBar(show: Boolean)

    fun getLastSyncTimestamp(): Flow<Long>

    suspend fun setLastSyncTimestamp(timestamp: Long)

    fun getDailyWrapUpTime(): Flow<Pair<Int, Int>>

    suspend fun setDailyWrapUpTime(
        hour: Int,
        minute: Int
    )

    fun getRouteUnlinkedToPrimary(): Flow<Boolean> = kotlinx.coroutines.flow.flowOf(false)

    suspend fun setRouteUnlinkedToPrimary(enabled: Boolean) {}

    suspend fun hasRequestedReview(): Boolean = false

    suspend fun markReviewRequested() {}

    suspend fun incrementConfirmedTxnCount(delta: Int = 1): Int = 0
}
