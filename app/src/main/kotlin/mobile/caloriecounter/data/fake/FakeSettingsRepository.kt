package mobile.caloriecounter.data.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import mobile.caloriecounter.domain.SettingsRepository

class FakeSettingsRepository(
    dailyGoalKcal: Int = 2000,
    allowCloudRecognition: Boolean = false,
    notificationPermissionAsked: Boolean = false,
) : SettingsRepository {

    private val goal = MutableStateFlow(dailyGoalKcal)
    private val allowCloud = MutableStateFlow(allowCloudRecognition)
    private val notificationAsked = MutableStateFlow(notificationPermissionAsked)

    override fun observeDailyGoalKcal(): Flow<Int> = goal

    override suspend fun setDailyGoalKcal(kcal: Int) {
        goal.value = kcal
    }

    override fun observeAllowCloudRecognition(): Flow<Boolean> = allowCloud

    override suspend fun setAllowCloudRecognition(allowed: Boolean) {
        allowCloud.value = allowed
    }

    override fun observeNotificationPermissionAsked(): Flow<Boolean> = notificationAsked

    override suspend fun setNotificationPermissionAsked(asked: Boolean) {
        notificationAsked.value = asked
    }
}
