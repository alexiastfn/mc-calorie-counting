package mobile.caloriecounter.domain

import kotlinx.coroutines.flow.Flow
import java.time.Duration

/** Food data. M1: in-memory fake. M2: Room cache refreshed from Open Food Facts. */
interface FoodRepository {
    /** Foods whose name or brand contains [query] (case-insensitive); empty query returns all. */
    fun search(query: String): Flow<List<Food>>

    suspend fun refreshSearch(query: String): Result<Unit>

    suspend fun refreshStale(olderThan: Duration): Result<Unit>

    fun observeFood(id: String): Flow<Food?>
}
