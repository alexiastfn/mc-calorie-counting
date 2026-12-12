package mobile.caloriecounter.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import mobile.caloriecounter.data.local.DailyGoalDao
import mobile.caloriecounter.data.local.DailyGoalEntity
import mobile.caloriecounter.domain.SettingsRepository
import java.io.IOException
import java.time.LocalDate

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val dailyGoalDao: DailyGoalDao,
    private val today: () -> LocalDate = LocalDate::now,
) : SettingsRepository {

    private val preferences: Flow<Preferences> = dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    override fun observeDailyGoalKcal(): Flow<Int> =
        preferences.map { it[KEY_DAILY_GOAL_KCAL] ?: DEFAULT_DAILY_GOAL_KCAL }

    override suspend fun setDailyGoalKcal(kcal: Int) {
        dataStore.edit { it[KEY_DAILY_GOAL_KCAL] = kcal }
        dailyGoalDao.upsert(DailyGoalEntity(date = today(), kcalTarget = kcal))
    }

    override fun observeAllowCloudRecognition(): Flow<Boolean> =
        preferences.map { it[KEY_ALLOW_CLOUD_RECOGNITION] ?: false }

    override suspend fun setAllowCloudRecognition(allowed: Boolean) {
        dataStore.edit { it[KEY_ALLOW_CLOUD_RECOGNITION] = allowed }
    }

    override fun observeNotificationPermissionAsked(): Flow<Boolean> =
        preferences.map { it[KEY_NOTIFICATION_PERMISSION_ASKED] ?: false }

    override suspend fun setNotificationPermissionAsked(asked: Boolean) {
        dataStore.edit { it[KEY_NOTIFICATION_PERMISSION_ASKED] = asked }
    }

    companion object {
        const val DEFAULT_DAILY_GOAL_KCAL = 2000

        private val KEY_DAILY_GOAL_KCAL = intPreferencesKey("daily_goal_kcal")
        private val KEY_ALLOW_CLOUD_RECOGNITION = booleanPreferencesKey("allow_cloud_recognition")
        private val KEY_NOTIFICATION_PERMISSION_ASKED = booleanPreferencesKey("notification_permission_asked")

        fun create(context: Context, dailyGoalDao: DailyGoalDao): DataStoreSettingsRepository =
            DataStoreSettingsRepository(
                dataStore = context.applicationContext.settingsDataStore,
                dailyGoalDao = dailyGoalDao,
            )
    }
}
