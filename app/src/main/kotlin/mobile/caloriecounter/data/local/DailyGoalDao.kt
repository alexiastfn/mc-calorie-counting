package mobile.caloriecounter.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface DailyGoalDao {

    @Upsert
    suspend fun upsert(goal: DailyGoalEntity)

    @Query("SELECT * FROM daily_goals WHERE date <= :date ORDER BY date DESC LIMIT 1")
    fun observeGoalForDate(date: LocalDate): Flow<DailyGoalEntity?>

    @Query("SELECT * FROM daily_goals ORDER BY date DESC")
    fun observeAll(): Flow<List<DailyGoalEntity>>
}
