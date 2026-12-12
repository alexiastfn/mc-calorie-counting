package mobile.caloriecounter.domain

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeDailyGoalKcal(): Flow<Int>

    suspend fun setDailyGoalKcal(kcal: Int)

    fun observeAllowCloudRecognition(): Flow<Boolean>

    suspend fun setAllowCloudRecognition(allowed: Boolean)

    fun observeNotificationPermissionAsked(): Flow<Boolean>

    suspend fun setNotificationPermissionAsked(asked: Boolean)
}
