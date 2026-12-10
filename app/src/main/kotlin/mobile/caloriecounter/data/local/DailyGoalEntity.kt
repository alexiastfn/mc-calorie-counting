package mobile.caloriecounter.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "daily_goals")
data class DailyGoalEntity(
    @PrimaryKey val date: LocalDate,
    val kcalTarget: Int,
)
