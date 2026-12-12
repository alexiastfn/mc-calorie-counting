package mobile.caloriecounter.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mobile.caloriecounter.data.local.MealDao
import mobile.caloriecounter.data.local.MealEntryEntity
import mobile.caloriecounter.data.sync.SyncScheduler
import mobile.caloriecounter.domain.DaySummary
import mobile.caloriecounter.domain.MealEntry
import mobile.caloriecounter.domain.MealRepository
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.MealWithFood
import mobile.caloriecounter.domain.SyncState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

class OfflineFirstMealRepository(
    private val mealDao: MealDao,
    private val syncScheduler: SyncScheduler,
    private val nowLocal: () -> LocalDateTime = LocalDateTime::now,
    private val nowInstant: () -> Instant = Instant::now,
    private val newUuid: () -> String = { UUID.randomUUID().toString() },
) : MealRepository {

    override fun observeDay(date: LocalDate): Flow<List<MealWithFood>> =
        mealDao.observeEntriesForDay(date.atStartOfDay(), date.plusDays(1).atStartOfDay())
            .map { entries -> entries.map { it.toDomain() } }

    override fun observeEntry(id: Long): Flow<MealWithFood?> =
        mealDao.observeEntryById(id).map { it?.toDomain() }

    override fun observeHistory(): Flow<List<DaySummary>> =
        mealDao.observeHistory().map { rows -> rows.map { it.toDomain() } }

    override suspend fun log(foodId: String, grams: Double, mealType: MealType): Long {
        val id = mealDao.insert(
            MealEntryEntity(
                uuid = newUuid(),
                foodId = foodId,
                grams = grams,
                mealType = mealType,
                loggedAt = nowLocal(),
                updatedAt = nowInstant(),
                deleted = false,
                syncState = SyncState.PENDING,
            ),
        )
        syncScheduler.scheduleUpload()
        return id
    }

    override suspend fun update(entry: MealEntry) {
        mealDao.update(
            MealEntryEntity(
                id = entry.id,
                uuid = entry.uuid,
                foodId = entry.foodId,
                grams = entry.grams,
                mealType = entry.mealType,
                loggedAt = entry.loggedAt,
                updatedAt = nowInstant(),
                deleted = false,
                syncState = SyncState.PENDING,
            ),
        )
        syncScheduler.scheduleUpload()
    }

    override suspend fun delete(id: Long) {
        mealDao.markDeleted(
            id = id,
            updatedAt = nowInstant(),
            syncState = SyncState.PENDING,
        )
        syncScheduler.scheduleUpload()
    }
}
