package mobile.caloriecounter.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import mobile.caloriecounter.domain.DaySummary
import mobile.caloriecounter.domain.SyncState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

data class DaySummaryRow(
    val date: LocalDate,
    val totalKcal: Double,
    val entryCount: Int,
) {
    fun toDomain(): DaySummary = DaySummary(
        date = date,
        totalKcal = totalKcal,
        entryCount = entryCount,
    )
}

@Dao
interface MealDao {

    @Transaction
    @Query(
        """
        SELECT * FROM meal_entries
        WHERE deleted = 0 AND loggedAt >= :start AND loggedAt < :end
        ORDER BY loggedAt ASC
        """,
    )
    fun observeEntriesForDay(start: LocalDateTime, end: LocalDateTime): Flow<List<MealEntryWithFood>>

    @Transaction
    @Query("SELECT * FROM meal_entries WHERE id = :id AND deleted = 0")
    fun observeEntryById(id: Long): Flow<MealEntryWithFood?>

    @Query(
        """
        SELECT COALESCE(SUM(m.grams * COALESCE(f.kcalPer100g, 0.0) / 100.0), 0.0)
        FROM meal_entries m
        INNER JOIN food_items f ON m.foodId = f.id
        WHERE m.deleted = 0 AND m.loggedAt >= :start AND m.loggedAt < :end
        """,
    )
    fun observeDayTotalKcal(start: LocalDateTime, end: LocalDateTime): Flow<Double>

    @Query(
        """
        SELECT substr(m.loggedAt, 1, 10) AS date,
               COALESCE(SUM(m.grams * COALESCE(f.kcalPer100g, 0.0) / 100.0), 0.0) AS totalKcal,
               COUNT(*) AS entryCount
        FROM meal_entries m
        INNER JOIN food_items f ON m.foodId = f.id
        WHERE m.deleted = 0
        GROUP BY substr(m.loggedAt, 1, 10)
        ORDER BY date DESC
        """,
    )
    fun observeHistory(): Flow<List<DaySummaryRow>>

    @Insert
    suspend fun insert(entry: MealEntryEntity): Long

    @Update
    suspend fun update(entry: MealEntryEntity)

    @Query("SELECT * FROM meal_entries WHERE id = :id")
    suspend fun getById(id: Long): MealEntryEntity?

    @Query(
        """
        UPDATE meal_entries
        SET deleted = 1, syncState = :syncState, updatedAt = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun markDeleted(
        id: Long,
        updatedAt: Instant,
        syncState: SyncState = SyncState.PENDING,
    )

    @Query("SELECT * FROM meal_entries WHERE syncState = 'PENDING' ORDER BY updatedAt ASC")
    suspend fun pendingEntries(): List<MealEntryEntity>

    @Query("UPDATE meal_entries SET syncState = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markSynced(uuids: List<String>)

    @Query("UPDATE meal_entries SET syncState = 'FAILED' WHERE uuid IN (:uuids)")
    suspend fun markFailed(uuids: List<String>)

    @Query("DELETE FROM meal_entries WHERE deleted = 1 AND syncState = 'SYNCED'")
    suspend fun purgeSyncedTombstones(): Int
}
