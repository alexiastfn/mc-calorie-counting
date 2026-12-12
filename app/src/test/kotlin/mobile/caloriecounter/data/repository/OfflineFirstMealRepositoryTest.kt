package mobile.caloriecounter.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import mobile.caloriecounter.data.local.DaySummaryRow
import mobile.caloriecounter.data.local.FoodItemEntity
import mobile.caloriecounter.data.local.FoodSource
import mobile.caloriecounter.data.local.MealDao
import mobile.caloriecounter.data.local.MealEntryEntity
import mobile.caloriecounter.data.local.MealEntryWithFood
import mobile.caloriecounter.data.sync.SyncScheduler
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.SyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicLong

class OfflineFirstMealRepositoryTest {

    private val day = LocalDate.of(2026, 11, 20)
    private val baseInstant = Instant.parse("2026-11-20T10:00:00Z")

    private val banana = FoodItemEntity(
        id = "manual-banana",
        name = "Banana",
        brand = null,
        kcalPer100g = 89.0,
        proteinPer100g = 1.1,
        carbsPer100g = 22.8,
        fatPer100g = 0.3,
        imageUrl = null,
        source = FoodSource.MANUAL,
        lastFetchedAt = baseInstant,
    )

    private val nutella = FoodItemEntity(
        id = "3017620422003",
        name = "Nutella",
        brand = "Ferrero",
        kcalPer100g = 539.0,
        proteinPer100g = 6.3,
        carbsPer100g = 57.5,
        fatPer100g = 30.9,
        imageUrl = null,
        source = FoodSource.OFF,
        lastFetchedAt = baseInstant,
    )

    @Test
    fun `log while offline inserts pending entry visible to UI and schedules upload`() = runTest {
        val dao = FakeMealDao(listOf(banana))
        val scheduler = FakeSyncScheduler()
        var currentInstant = baseInstant
        val repo = OfflineFirstMealRepository(
            mealDao = dao,
            syncScheduler = scheduler,
            nowLocal = { day.atTime(8, 30) },
            nowInstant = { currentInstant },
        )

        val id = repo.log(banana.id, grams = 120.0, mealType = MealType.BREAKFAST)

        val dayMeals = repo.observeDay(day).first()
        assertEquals(1, dayMeals.size)
        val logged = dayMeals.single()
        assertEquals(id, logged.entry.id)
        assertTrue(logged.entry.uuid.isNotBlank())
        assertEquals(120.0, logged.entry.grams, 1e-9)
        assertEquals(MealType.BREAKFAST, logged.entry.mealType)
        assertEquals(baseInstant, logged.entry.updatedAt)
        assertEquals(SyncState.PENDING, logged.entry.syncState)
        assertEquals("Banana", logged.food.name)
        assertEquals(logged, repo.observeEntry(id).first())
        assertEquals(1, scheduler.uploadCalls)
    }

    @Test
    fun `update sends a synced entry back to pending with a newer updatedAt and schedules upload`() = runTest {
        val dao = FakeMealDao(listOf(banana))
        val scheduler = FakeSyncScheduler()
        var currentInstant = baseInstant
        val repo = OfflineFirstMealRepository(
            mealDao = dao,
            syncScheduler = scheduler,
            nowLocal = { day.atTime(9, 0) },
            nowInstant = { currentInstant },
        )

        val id = repo.log(banana.id, grams = 100.0, mealType = MealType.BREAKFAST)
        val original = repo.observeEntry(id).first()!!.entry
        dao.markSynced(listOf(original.uuid))
        assertEquals(SyncState.SYNCED, repo.observeEntry(id).first()!!.entry.syncState)

        currentInstant = baseInstant.plusSeconds(300)
        val synced = repo.observeEntry(id).first()!!.entry
        repo.update(synced.copy(grams = 150.0, mealType = MealType.SNACK))

        val updated = repo.observeEntry(id).first()!!.entry
        assertEquals(original.uuid, updated.uuid)
        assertEquals(150.0, updated.grams, 1e-9)
        assertEquals(MealType.SNACK, updated.mealType)
        assertEquals(SyncState.PENDING, updated.syncState)
        assertEquals(baseInstant.plusSeconds(300), updated.updatedAt)
        assertFalse(dao.getById(id)!!.deleted)
        assertEquals(2, scheduler.uploadCalls)
    }

    @Test
    fun `delete marks entry as pending tombstone hidden from UI flows and schedules upload`() = runTest {
        val dao = FakeMealDao(listOf(banana))
        val scheduler = FakeSyncScheduler()
        var currentInstant = baseInstant
        val repo = OfflineFirstMealRepository(
            mealDao = dao,
            syncScheduler = scheduler,
            nowLocal = { day.atTime(12, 0) },
            nowInstant = { currentInstant },
        )

        val id = repo.log(banana.id, grams = 100.0, mealType = MealType.LUNCH)
        val uuid = repo.observeEntry(id).first()!!.entry.uuid
        dao.markSynced(listOf(uuid))

        currentInstant = baseInstant.plusSeconds(600)
        repo.delete(id)

        assertTrue(repo.observeDay(day).first().isEmpty())
        assertNull(repo.observeEntry(id).first())
        assertTrue(repo.observeHistory().first().isEmpty())

        val pending = dao.pendingEntries()
        assertEquals(1, pending.size)
        assertEquals(uuid, pending.single().uuid)
        assertTrue(pending.single().deleted)
        assertEquals(SyncState.PENDING, pending.single().syncState)
        assertEquals(baseInstant.plusSeconds(600), pending.single().updatedAt)
        assertEquals(2, scheduler.uploadCalls)
    }

    @Test
    fun `multiple logs get distinct uuids and aggregate in history`() = runTest {
        val dao = FakeMealDao(listOf(banana, nutella))
        val scheduler = FakeSyncScheduler()
        var currentTime = day.atTime(8, 0)
        val repo = OfflineFirstMealRepository(
            mealDao = dao,
            syncScheduler = scheduler,
            nowLocal = { currentTime },
            nowInstant = { baseInstant },
        )

        val id1 = repo.log(banana.id, grams = 100.0, mealType = MealType.BREAKFAST)
        currentTime = day.atTime(13, 0)
        val id2 = repo.log(nutella.id, grams = 50.0, mealType = MealType.LUNCH)

        val entry1 = repo.observeEntry(id1).first()!!.entry
        val entry2 = repo.observeEntry(id2).first()!!.entry
        assertNotEquals(entry1.uuid, entry2.uuid)

        val history = repo.observeHistory().first()
        assertEquals(1, history.size)
        assertEquals(day, history.single().date)
        assertEquals(2, history.single().entryCount)
        assertEquals(89.0 + 269.5, history.single().totalKcal, 1e-6)
        assertEquals(2, scheduler.uploadCalls)
    }

    private class FakeSyncScheduler : SyncScheduler {
        var uploadCalls = 0
            private set

        override fun scheduleUpload() {
            uploadCalls++
        }

        override fun schedulePeriodicRefresh() = Unit
    }

    private class FakeMealDao(foods: List<FoodItemEntity>) : MealDao {
        private val foodsById = foods.associateBy { it.id }
        private val entries = MutableStateFlow<List<MealEntryEntity>>(emptyList())
        private val nextId = AtomicLong(1L)

        override fun observeEntriesForDay(start: LocalDateTime, end: LocalDateTime): Flow<List<MealEntryWithFood>> =
            entries.map { list ->
                list
                    .filter { !it.deleted && !it.loggedAt.isBefore(start) && it.loggedAt.isBefore(end) }
                    .sortedBy { it.loggedAt }
                    .map { MealEntryWithFood(it, foodsById.getValue(it.foodId)) }
            }

        override fun observeEntryById(id: Long): Flow<MealEntryWithFood?> =
            entries.map { list ->
                list.find { it.id == id && !it.deleted }?.let { MealEntryWithFood(it, foodsById.getValue(it.foodId)) }
            }

        override fun observeDayTotalKcal(start: LocalDateTime, end: LocalDateTime): Flow<Double> =
            observeEntriesForDay(start, end).map { list ->
                list.sumOf { it.entry.grams * (it.food.kcalPer100g ?: 0.0) / 100.0 }
            }

        override fun observeHistory(): Flow<List<DaySummaryRow>> =
            entries.map { list ->
                list
                    .filter { !it.deleted }
                    .groupBy { it.loggedAt.toLocalDate() }
                    .map { (date, dayEntries) ->
                        val total = dayEntries.sumOf { entry ->
                            val kcal = foodsById.getValue(entry.foodId).kcalPer100g ?: 0.0
                            entry.grams * kcal / 100.0
                        }
                        DaySummaryRow(date, total, dayEntries.size)
                    }
                    .sortedByDescending { it.date }
            }

        override suspend fun insert(entry: MealEntryEntity): Long {
            val id = if (entry.id == 0L) nextId.getAndIncrement() else entry.id
            entries.update { it + entry.copy(id = id) }
            return id
        }

        override suspend fun update(entry: MealEntryEntity) {
            entries.update { list -> list.map { if (it.id == entry.id) entry else it } }
        }

        override suspend fun getById(id: Long): MealEntryEntity? =
            entries.value.find { it.id == id }

        override suspend fun markDeleted(id: Long, updatedAt: Instant, syncState: SyncState) {
            entries.update { list ->
                list.map {
                    if (it.id == id) it.copy(deleted = true, syncState = syncState, updatedAt = updatedAt) else it
                }
            }
        }

        override suspend fun pendingEntries(): List<MealEntryEntity> =
            entries.value.filter { it.syncState == SyncState.PENDING }.sortedBy { it.updatedAt }

        override suspend fun markSynced(uuids: List<String>) {
            val set = uuids.toSet()
            entries.update { list ->
                list.map { if (it.uuid in set) it.copy(syncState = SyncState.SYNCED) else it }
            }
        }

        override suspend fun markFailed(uuids: List<String>) {
            val set = uuids.toSet()
            entries.update { list ->
                list.map { if (it.uuid in set) it.copy(syncState = SyncState.FAILED) else it }
            }
        }

        override suspend fun purgeSyncedTombstones(): Int {
            var removed = 0
            entries.update { list ->
                val kept = list.filterNot { it.deleted && it.syncState == SyncState.SYNCED }
                removed = list.size - kept.size
                kept
            }
            return removed
        }
    }
}
