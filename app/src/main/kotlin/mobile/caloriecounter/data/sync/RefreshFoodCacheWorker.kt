package mobile.caloriecounter.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import mobile.caloriecounter.CalorieApp
import mobile.caloriecounter.domain.FoodRepository
import java.time.Duration

class RefreshFoodCacheWorker(
    appContext: Context,
    params: WorkerParameters,
    private val foodRepository: FoodRepository,
) : CoroutineWorker(appContext, params) {

    constructor(appContext: Context, params: WorkerParameters) : this(
        appContext = appContext,
        params = params,
        foodRepository = (appContext as CalorieApp).container.foodRepository,
    )

    override suspend fun doWork(): Result {
        val result = foodRepository.refreshStale(STALE_AGE)
        return if (result.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        val STALE_AGE: Duration = Duration.ofDays(7)
    }
}
