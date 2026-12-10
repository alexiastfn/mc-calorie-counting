package mobile.caloriecounter.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mobile.caloriecounter.data.fake.SampleData
import mobile.caloriecounter.data.seed.GenericFoods
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.SyncState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class MealDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var foodDao: FoodDao
    private lateinit var mealDao: MealDao
    private lateinit var dailyGoalDao: DailyGoalDao

    private val baseInstant = Instant.parse("2026-11-15T12:00:00Z")
    private val day = LocalDate.of(2026, 11, 15)
    private val dayStart = day.atStartOfDay()
    private val dayEnd = day.plusDays(1).atStartOfDay()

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

    private val incompleteFood = FoodItemEntity(
        id = "3033710065967",
        name = "Nesquik Cacao",
        brand = "Nestlé",
        kcalPer100g = null,
        proteinPer100g = null,
        carbsPer100g = null,
        fatPer100g = null,
        imageUrl = null,
        source = FoodSource.OFF,
        lastFetchedAt = baseInstant,
    )

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        foodDao = db.foodDao()
        mealDao = db.mealDao()
        dailyGoalDao = db.dailyGoalDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertAndObserveEntriesAndDayTotals() = runTest {
        foodDao.upsertFoods(listOf(nutella, banana, incompleteFood))

        mealDao.insert(meal("u-lunch", nutella.id, grams = 50.0, MealType.LUNCH, day.atTime(13, 0)))
        mealDao.insert(meal("u-breakfast", banana.id, grams = 100.0, MealType.BREAKFAST, day.atTime(8, 0)))
        mealDao.insert(meal("u-incomplete", incompleteFood.id, grams = 30.0, MealType.SNACK, day.atTime(16, 0)))
        mealDao.insert(meal("u-prev-day", banana.id, grams = 200.0, MealType.DINNER, day.minusDays(1).atTime(19, 0)))

        val dayEntries = mealDao.observeEntriesForDay(dayStart, dayEnd).first()
        assertEquals(listOf("u-breakfast", "u-lunch", "u-incomplete"), dayEntries.map { it.entry.uuid })
        assertEquals("Banana", dayEntries[0].food.name)
        assertEquals("Nutella", dayEntries[1].food.name)

        val dayTotal = mealDao.observeDayTotalKcal(dayStart, dayEnd).first()
        assertEquals(358.5, dayTotal, 1e-6)

        val history = mealDao.observeHistory().first()
        assertEquals(2, history.size)
        assertEquals(day, history[0].date)
        assertEquals(358.5, history[0].totalKcal, 1e-6)
        assertEquals(3, history[0].entryCount)
        assertEquals(day.minusDays(1), history[1].date)
        assertEquals(178.0, history[1].totalKcal, 1e-6)
        assertEquals(1, history[1].entryCount)
    }

    @Test
    fun softDeleteHidesEntryFromUiQueriesButKeepsPendingTombstone() = runTest {
        foodDao.upsertFoods(listOf(nutella, banana))
        val id1 = mealDao.insert(meal("u-1", nutella.id, grams = 100.0, MealType.BREAKFAST, day.atTime(8, 0), SyncState.SYNCED))
        val id2 = mealDao.insert(meal("u-2", banana.id, grams = 100.0, MealType.SNACK, day.atTime(11, 0), SyncState.SYNCED))

        mealDao.markDeleted(id = id1, updatedAt = baseInstant.plusSeconds(60))

        val visible = mealDao.observeEntriesForDay(dayStart, dayEnd).first()
        assertEquals(listOf(id2), visible.map { it.entry.id })
        assertNull(mealDao.observeEntryById(id1).first())
        assertEquals(89.0, mealDao.observeDayTotalKcal(dayStart, dayEnd).first(), 1e-6)

        val history = mealDao.observeHistory().first()
        assertEquals(1, history.single().entryCount)
        assertEquals(89.0, history.single().totalKcal, 1e-6)

        val pending = mealDao.pendingEntries()
        assertEquals(listOf("u-1"), pending.map { it.uuid })
        assertTrue(pending.single().deleted)
        assertEquals(SyncState.PENDING, pending.single().syncState)
    }

    @Test
    fun syncStateHelpersAndPurgeSyncedTombstones() = runTest {
        foodDao.upsertFoods(listOf(banana))
        val idActive = mealDao.insert(meal("u-active", banana.id, 100.0, MealType.LUNCH, day.atTime(12, 0)))
        val idFailed = mealDao.insert(meal("u-failed", banana.id, 50.0, MealType.SNACK, day.atTime(15, 0)))
        val idTombSynced = mealDao.insert(meal("u-tomb-synced", banana.id, 80.0, MealType.DINNER, day.atTime(19, 0)))
        val idTombPending = mealDao.insert(meal("u-tomb-pending", banana.id, 60.0, MealType.DINNER, day.atTime(20, 0)))

        mealDao.markDeleted(idTombSynced, updatedAt = baseInstant.plusSeconds(10))
        mealDao.markDeleted(idTombPending, updatedAt = baseInstant.plusSeconds(20))

        mealDao.markSynced(listOf("u-active", "u-tomb-synced"))
        mealDao.markFailed(listOf("u-failed"))

        val purged = mealDao.purgeSyncedTombstones()
        assertEquals(1, purged)

        assertNull(mealDao.getById(idTombSynced))
        assertEquals(SyncState.SYNCED, mealDao.getById(idActive)?.syncState)
        assertEquals(SyncState.FAILED, mealDao.getById(idFailed)?.syncState)
        assertEquals(listOf("u-tomb-pending"), mealDao.pendingEntries().map { it.uuid })
    }

    @Test
    fun foodSearchUpsertAndStaleEvictionProtectLoggedFoods() = runTest {
        val oldInstant = baseInstant.minusSeconds(100L * 24 * 3600)
        val loggedOldOff = nutella.copy(lastFetchedAt = oldInstant)
        val unusedOldOff = FoodItemEntity(
            id = "9999999999999",
            name = "Old Snack",
            brand = "UnusedBrand",
            kcalPer100g = 400.0,
            proteinPer100g = 5.0,
            carbsPer100g = 50.0,
            fatPer100g = 20.0,
            imageUrl = null,
            source = FoodSource.OFF,
            lastFetchedAt = oldInstant,
        )
        foodDao.upsertFoods(listOf(loggedOldOff, unusedOldOff, banana))

        assertEquals(listOf(nutella.id), foodDao.searchFoods("ferrero").first().map { it.id })
        assertEquals(listOf(banana.id), foodDao.searchFoods("  ban ").first().map { it.id })
        assertEquals(3, foodDao.searchFoods("").first().size)

        mealDao.insert(meal("u-nut", loggedOldOff.id, 30.0, MealType.BREAKFAST, day.atTime(9, 0)))
        foodDao.upsertFood(loggedOldOff.copy(kcalPer100g = 540.0))
        assertEquals(162.0, mealDao.observeDayTotalKcal(dayStart, dayEnd).first(), 1e-6)

        val cutoff = baseInstant.minusSeconds(7L * 24 * 3600)
        assertEquals(setOf(loggedOldOff.id, unusedOldOff.id), foodDao.staleFoods(cutoff).map { it.id }.toSet())
        assertEquals(
            listOf(loggedOldOff.id),
            foodDao.staleLoggedFoods(cutoff, day.minusDays(30).atStartOfDay()).map { it.id },
        )

        val deleted = foodDao.deleteUnusedOlderThan(baseInstant.minusSeconds(90L * 24 * 3600))
        assertEquals(1, deleted)
        assertNull(foodDao.observeFood(unusedOldOff.id).first())
        assertEquals(loggedOldOff.id, foodDao.observeFood(loggedOldOff.id).first()?.id)
        assertEquals(banana.id, foodDao.observeFood(banana.id).first()?.id)
    }

    @Test
    fun dailyGoalHistoryReturnsTargetActiveOnDate() = runTest {
        dailyGoalDao.upsert(DailyGoalEntity(LocalDate.of(2026, 11, 1), 2200))
        dailyGoalDao.upsert(DailyGoalEntity(LocalDate.of(2026, 11, 10), 1800))

        assertEquals(2200, dailyGoalDao.observeGoalForDate(LocalDate.of(2026, 11, 5)).first()?.kcalTarget)
        assertEquals(1800, dailyGoalDao.observeGoalForDate(LocalDate.of(2026, 11, 10)).first()?.kcalTarget)
        assertEquals(1800, dailyGoalDao.observeGoalForDate(LocalDate.of(2026, 11, 20)).first()?.kcalTarget)
        assertNull(dailyGoalDao.observeGoalForDate(LocalDate.of(2026, 10, 31)).first())
    }

    @Test
    fun seedCallbackPopulatesSampleAndGenericFoodsOnCreate() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val seededDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(DatabaseSeed.callback(context) { baseInstant })
            .allowMainThreadQueries()
            .build()
        try {
            val expectedCount = (SampleData.foods + GenericFoods.load(context)).distinctBy { it.id }.size
            assertEquals(expectedCount, seededDb.foodDao().count())
            assertEquals("Nutella", seededDb.foodDao().observeFood("3017620422003").first()?.name)
            assertEquals("Apple, raw", seededDb.foodDao().observeFood("generic-apple").first()?.name)
        } finally {
            seededDb.close()
        }
    }

    private fun meal(
        uuid: String,
        foodId: String,
        grams: Double,
        mealType: MealType,
        loggedAt: LocalDateTime,
        syncState: SyncState = SyncState.PENDING,
    ) = MealEntryEntity(
        uuid = uuid,
        foodId = foodId,
        grams = grams,
        mealType = mealType,
        loggedAt = loggedAt,
        updatedAt = baseInstant,
        deleted = false,
        syncState = syncState,
    )
}
