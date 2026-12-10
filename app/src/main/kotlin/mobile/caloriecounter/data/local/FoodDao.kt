package mobile.caloriecounter.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDateTime

@Dao
interface FoodDao {

    @Query(
        """
        SELECT * FROM food_items
        WHERE trim(:query) = ''
           OR name LIKE '%' || trim(:query) || '%'
           OR brand LIKE '%' || trim(:query) || '%'
        ORDER BY name COLLATE NOCASE ASC
        """,
    )
    fun searchFoods(query: String): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items WHERE id = :id")
    fun observeFood(id: String): Flow<FoodItemEntity?>

    @Upsert
    suspend fun upsertFoods(foods: List<FoodItemEntity>)

    @Upsert
    suspend fun upsertFood(food: FoodItemEntity)

    @Query(
        """
        SELECT * FROM food_items
        WHERE source = 'OFF' AND lastFetchedAt < :olderThan
        ORDER BY lastFetchedAt ASC
        """,
    )
    suspend fun staleFoods(olderThan: Instant): List<FoodItemEntity>

    @Query(
        """
        SELECT DISTINCT f.* FROM food_items f
        INNER JOIN meal_entries m ON m.foodId = f.id
        WHERE f.source = 'OFF'
          AND f.lastFetchedAt < :olderThan
          AND m.deleted = 0
          AND m.loggedAt >= :loggedSince
        ORDER BY f.lastFetchedAt ASC
        LIMIT :limit
        """,
    )
    suspend fun staleLoggedFoods(
        olderThan: Instant,
        loggedSince: LocalDateTime,
        limit: Int = 50,
    ): List<FoodItemEntity>

    @Query(
        """
        DELETE FROM food_items
        WHERE source = 'OFF'
          AND lastFetchedAt < :olderThan
          AND id NOT IN (SELECT DISTINCT foodId FROM meal_entries)
        """,
    )
    suspend fun deleteUnusedOlderThan(olderThan: Instant): Int

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun count(): Int
}
