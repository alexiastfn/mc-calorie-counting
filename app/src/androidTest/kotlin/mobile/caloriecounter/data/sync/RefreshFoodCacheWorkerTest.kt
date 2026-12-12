package mobile.caloriecounter.data.sync

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mobile.caloriecounter.domain.Food
import mobile.caloriecounter.domain.FoodRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Duration

@RunWith(AndroidJUnit4::class)
class RefreshFoodCacheWorkerTest {

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun refreshSuccessReturnsSuccessWithSevenDayDuration() = runTest {
        val repo = RecordingFoodRepository(Result.success(Unit))
        val worker = buildWorker(repo)

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(listOf(Duration.ofDays(7)), repo.refreshStaleCalls)
    }

    @Test
    fun refreshFailureReturnsRetry() = runTest {
        val repo = RecordingFoodRepository(Result.failure(IOException("offline")))
        val worker = buildWorker(repo)

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
        assertEquals(listOf(Duration.ofDays(7)), repo.refreshStaleCalls)
    }

    private fun buildWorker(foodRepository: FoodRepository): RefreshFoodCacheWorker =
        TestListenableWorkerBuilder<RefreshFoodCacheWorker>(context)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker = RefreshFoodCacheWorker(
                        appContext = appContext,
                        params = workerParameters,
                        foodRepository = foodRepository,
                    )
                },
            )
            .build()

    private class RecordingFoodRepository(
        private val refreshResult: Result<Unit>,
    ) : FoodRepository {
        val refreshStaleCalls = mutableListOf<Duration>()

        override fun search(query: String): Flow<List<Food>> = flowOf(emptyList())

        override suspend fun refreshSearch(query: String): Result<Unit> = Result.success(Unit)

        override suspend fun refreshStale(olderThan: Duration): Result<Unit> {
            refreshStaleCalls += olderThan
            return refreshResult
        }

        override fun observeFood(id: String): Flow<Food?> = flowOf(null)
    }
}
