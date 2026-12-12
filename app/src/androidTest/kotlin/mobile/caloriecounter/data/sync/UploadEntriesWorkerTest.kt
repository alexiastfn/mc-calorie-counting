package mobile.caloriecounter.data.sync

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.test.runTest
import mobile.caloriecounter.data.fake.FakeMealBackupApi
import mobile.caloriecounter.data.local.AppDatabase
import mobile.caloriecounter.data.local.FoodItemEntity
import mobile.caloriecounter.data.local.FoodSource
import mobile.caloriecounter.data.local.MealDao
import mobile.caloriecounter.data.local.MealEntryEntity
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
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class UploadEntriesWorkerTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var mealDao: MealDao

    private val baseInstant = Instant.parse("2026-11-25T10:00:00Z")
    private val loggedAt = LocalDateTime.of(2026, 11, 25, 12, 0)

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

    @Before
    fun setUp() = runTest {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        mealDao = db.mealDao()
        db.foodDao().upsertFood(banana)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun successMarksEntriesSyncedPurgesTombstonesAndNotifies() = runTest {
        val backupApi = FakeMealBackupApi()
        val notifiedCounts = mutableListOf<Int>()

        val activeId = mealDao.insert(entry("u-active"))
        val deletedId = mealDao.insert(entry("u-deleted"))
        mealDao.markDeleted(deletedId, updatedAt = baseInstant.plusSeconds(30))

        val worker = buildWorker(backupApi, notifiedCounts::add)
        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(SyncState.SYNCED, mealDao.getById(activeId)?.syncState)
        assertNull(mealDao.getById(deletedId))
        assertTrue(mealDao.pendingEntries().isEmpty())
        assertTrue("u-active" in backupApi.entries)
        assertEquals(1, backupApi.upsertCalls)
        assertEquals(1, backupApi.deleteCalls)
        assertEquals(listOf(2), notifiedCounts)
    }

    @Test
    fun backupUnavailableReturnsRetryAndLeavesEntriesPending() = runTest {
        val backupApi = FakeMealBackupApi(isAvailable = false)
        val notifiedCounts = mutableListOf<Int>()
        val id = mealDao.insert(entry("u-offline"))

        val worker = buildWorker(backupApi, notifiedCounts::add)
        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
        assertEquals(SyncState.PENDING, mealDao.getById(id)?.syncState)
        assertEquals(listOf("u-offline"), mealDao.pendingEntries().map { it.uuid })
        assertTrue(notifiedCounts.isEmpty())
    }

    @Test
    fun rejectedEntryIsMarkedFailedWhileAcceptedContinues() = runTest {
        val backupApi = FakeMealBackupApi(rejectedUuids = setOf("u-rejected"))
        val notifiedCounts = mutableListOf<Int>()

        val goodId = mealDao.insert(entry("u-good"))
        val badId = mealDao.insert(entry("u-rejected"))

        val worker = buildWorker(backupApi, notifiedCounts::add)
        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(SyncState.SYNCED, mealDao.getById(goodId)?.syncState)
        assertEquals(SyncState.FAILED, mealDao.getById(badId)?.syncState)
        assertTrue(mealDao.pendingEntries().isEmpty())
        assertTrue("u-good" in backupApi.entries)
        assertTrue("u-rejected" !in backupApi.entries)
        assertEquals(listOf(1), notifiedCounts)
    }

    @Test
    fun emptyPendingQueueSucceedsWithoutCallingBackupOrNotifying() = runTest {
        val backupApi = FakeMealBackupApi()
        val notifiedCounts = mutableListOf<Int>()

        val worker = buildWorker(backupApi, notifiedCounts::add)
        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(0, backupApi.upsertCalls)
        assertEquals(0, backupApi.deleteCalls)
        assertTrue(notifiedCounts.isEmpty())
    }

    @Test
    fun largeBatchIsChunkedToRespect500WriteLimit() = runTest {
        val backupApi = FakeMealBackupApi()
        val notifiedCounts = mutableListOf<Int>()

        repeat(505) { index ->
            mealDao.insert(entry("u-$index"))
        }

        val worker = buildWorker(backupApi, notifiedCounts::add)
        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(2, backupApi.upsertCalls)
        assertEquals(505, backupApi.entries.size)
        assertTrue(mealDao.pendingEntries().isEmpty())
        assertEquals(listOf(505), notifiedCounts)
    }

    private fun buildWorker(
        backupApi: FakeMealBackupApi,
        onBackedUp: (Int) -> Unit,
    ): UploadEntriesWorker = TestListenableWorkerBuilder<UploadEntriesWorker>(context)
        .setWorkerFactory(
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker = UploadEntriesWorker(
                    appContext = appContext,
                    params = workerParameters,
                    mealDao = mealDao,
                    backupApi = backupApi,
                    onBackedUp = onBackedUp,
                )
            },
        )
        .build()

    private fun entry(uuid: String) = MealEntryEntity(
        uuid = uuid,
        foodId = banana.id,
        grams = 100.0,
        mealType = MealType.LUNCH,
        loggedAt = loggedAt,
        updatedAt = baseInstant,
        deleted = false,
        syncState = SyncState.PENDING,
    )
}
