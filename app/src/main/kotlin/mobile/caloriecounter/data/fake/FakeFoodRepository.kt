package mobile.caloriecounter.data.fake

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import mobile.caloriecounter.domain.Food
import mobile.caloriecounter.domain.FoodRepository
import java.io.IOException
import java.time.Duration

/** In-memory [FoodRepository]. Replaced by a Room + Open Food Facts implementation in M2. */
class FakeFoodRepository(
    localFoods: List<Food>,
    private val remoteFoods: List<Food> = emptyList(),
    private val isOnline: () -> Boolean = { true },
    private val networkDelayMs: Long = 0,
) : FoodRepository {

    private val foods = MutableStateFlow(localFoods)

    val localFoods: StateFlow<List<Food>> = foods.asStateFlow()

    override fun search(query: String): Flow<List<Food>> = foods.map { all -> all.matching(query) }

    override suspend fun refreshSearch(query: String): Result<Unit> {
        if (!isOnline()) return Result.failure(IOException("No network"))
        delay(networkDelayMs)
        val fetched = remoteFoods.matching(query)
        foods.update { local ->
            val fetchedIds = fetched.map { it.id }.toSet()
            local.filterNot { it.id in fetchedIds } + fetched
        }
        return Result.success(Unit)
    }

    override suspend fun refreshStale(olderThan: Duration): Result<Unit> = Result.success(Unit)

    override fun observeFood(id: String): Flow<Food?> = foods.map { all -> all.find { it.id == id } }

    private fun List<Food>.matching(query: String): List<Food> {
        val q = query.trim()
        if (q.isEmpty()) return this
        return filter {
            it.name.contains(q, ignoreCase = true) || it.brand?.contains(q, ignoreCase = true) == true
        }
    }
}
