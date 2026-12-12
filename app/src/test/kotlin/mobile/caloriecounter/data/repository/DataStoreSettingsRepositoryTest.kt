package mobile.caloriecounter.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import mobile.caloriecounter.data.local.DailyGoalDao
import mobile.caloriecounter.data.local.DailyGoalEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class DataStoreSettingsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `defaults are returned before any preference is written`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "defaults.preferences_pb") },
        )
        val repo = DataStoreSettingsRepository(dataStore, FakeDailyGoalDao())

        assertEquals(DataStoreSettingsRepository.DEFAULT_DAILY_GOAL_KCAL, repo.observeDailyGoalKcal().first())
        assertFalse(repo.observeAllowCloudRecognition().first())
        assertFalse(repo.observeNotificationPermissionAsked().first())
    }

    @Test
    fun `setting daily goal updates datastore and records DailyGoal history`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "goal.preferences_pb") },
        )
        val goalDao = FakeDailyGoalDao()
        var currentDate = LocalDate.of(2026, 11, 20)
        val repo = DataStoreSettingsRepository(dataStore, goalDao, today = { currentDate })

        repo.setDailyGoalKcal(2300)
        assertEquals(2300, repo.observeDailyGoalKcal().first())
        assertEquals(
            DailyGoalEntity(LocalDate.of(2026, 11, 20), 2300),
            goalDao.observeGoalForDate(LocalDate.of(2026, 11, 20)).first(),
        )

        currentDate = LocalDate.of(2026, 11, 25)
        repo.setDailyGoalKcal(1900)
        assertEquals(1900, repo.observeDailyGoalKcal().first())
        assertEquals(2300, goalDao.observeGoalForDate(LocalDate.of(2026, 11, 22)).first()?.kcalTarget)
        assertEquals(1900, goalDao.observeGoalForDate(LocalDate.of(2026, 11, 25)).first()?.kcalTarget)
    }

    @Test
    fun `cloud recognition and notification permission asked flags persist`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "flags.preferences_pb") },
        )
        val repo = DataStoreSettingsRepository(dataStore, FakeDailyGoalDao())

        repo.setAllowCloudRecognition(true)
        repo.setNotificationPermissionAsked(true)

        assertTrue(repo.observeAllowCloudRecognition().first())
        assertTrue(repo.observeNotificationPermissionAsked().first())

        repo.setAllowCloudRecognition(false)
        assertFalse(repo.observeAllowCloudRecognition().first())
    }

    private class FakeDailyGoalDao : DailyGoalDao {
        private val goals = MutableStateFlow<Map<LocalDate, DailyGoalEntity>>(emptyMap())

        override suspend fun upsert(goal: DailyGoalEntity) {
            goals.update { it + (goal.date to goal) }
        }

        override fun observeGoalForDate(date: LocalDate): Flow<DailyGoalEntity?> =
            goals.map { map ->
                map.values.filter { !it.date.isAfter(date) }.maxByOrNull { it.date }
            }

        override fun observeAll(): Flow<List<DailyGoalEntity>> =
            goals.map { map -> map.values.sortedByDescending { it.date } }
    }
}
