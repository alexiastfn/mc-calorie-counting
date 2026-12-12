package mobile.caloriecounter.data.repository

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mobile.caloriecounter.data.local.FoodDao
import mobile.caloriecounter.data.local.FoodSource
import mobile.caloriecounter.data.local.toEntity
import mobile.caloriecounter.data.remote.off.OpenFoodFactsDataSource
import mobile.caloriecounter.data.remote.off.OpenFoodFactsException
import mobile.caloriecounter.domain.Food
import mobile.caloriecounter.domain.FoodRepository
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime

class OfflineFirstFoodRepository(
    private val foodDao: FoodDao,
    private val openFoodFacts: OpenFoodFactsDataSource,
    private val nowInstant: () -> Instant = Instant::now,
    private val nowLocal: () -> LocalDateTime = LocalDateTime::now,
    private val pause: suspend (Duration) -> Unit = { delay(it.toMillis()) },
) : FoodRepository {

    override fun search(query: String): Flow<List<Food>> =
        foodDao.searchFoods(query).map { foods -> foods.map { it.toDomain() } }

    override fun observeFood(id: String): Flow<Food?> =
        foodDao.observeFood(id).map { it?.toDomain() }

    override suspend fun refreshSearch(query: String): Result<Unit> =
        openFoodFacts.search(query).map { foods ->
            if (foods.isNotEmpty()) {
                val fetchedAt = nowInstant()
                foodDao.upsertFoods(foods.map { it.toEntity(FoodSource.OFF, fetchedAt) })
            }
        }

    suspend fun byBarcode(barcode: String): Result<Food?> =
        openFoodFacts.byBarcode(barcode).map { food ->
            food?.also { foodDao.upsertFood(it.toEntity(FoodSource.OFF, nowInstant())) }
        }

    override suspend fun refreshStale(olderThan: Duration): Result<Unit> {
        val now = nowInstant()
        val stale = foodDao.staleLoggedFoods(
            olderThan = now.minus(olderThan),
            loggedSince = nowLocal().minusDays(LOGGED_WITHIN_DAYS),
            limit = MAX_REFRESH_PER_RUN,
        )
        var stoppedBy: Throwable? = null
        for ((index, food) in stale.withIndex()) {
            if (index > 0) pause(BARCODE_LOOKUP_INTERVAL)
            val error = byBarcode(food.id).exceptionOrNull()
            if (error is OpenFoodFactsException.RateLimited || error is OpenFoodFactsException.Unavailable) {
                stoppedBy = error
                break
            }
        }
        foodDao.deleteUnusedOlderThan(now.minus(EVICT_UNUSED_AFTER))
        return stoppedBy?.let { Result.failure(it) } ?: Result.success(Unit)
    }

    companion object {
        const val LOGGED_WITHIN_DAYS = 30L
        const val MAX_REFRESH_PER_RUN = 50
        val BARCODE_LOOKUP_INTERVAL: Duration = Duration.ofSeconds(4)
        val EVICT_UNUSED_AFTER: Duration = Duration.ofDays(90)
    }
}
