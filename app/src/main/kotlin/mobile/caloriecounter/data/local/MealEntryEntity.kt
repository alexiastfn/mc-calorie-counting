package mobile.caloriecounter.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import mobile.caloriecounter.domain.MealEntry
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.MealWithFood
import mobile.caloriecounter.domain.SyncState
import java.time.Instant
import java.time.LocalDateTime

@Entity(
    tableName = "meal_entries",
    foreignKeys = [
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["foodId"]),
        Index(value = ["loggedAt"]),
    ],
)
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    val foodId: String,
    val grams: Double,
    val mealType: MealType,
    val loggedAt: LocalDateTime,
    val updatedAt: Instant,
    val deleted: Boolean = false,
    val syncState: SyncState = SyncState.PENDING,
) {
    fun toDomain(): MealEntry = MealEntry(
        id = id,
        uuid = uuid,
        foodId = foodId,
        grams = grams,
        mealType = mealType,
        loggedAt = loggedAt,
        updatedAt = updatedAt,
        syncState = syncState,
    )
}

data class MealEntryWithFood(
    @Embedded val entry: MealEntryEntity,
    @Relation(
        parentColumn = "foodId",
        entityColumn = "id",
    )
    val food: FoodItemEntity,
) {
    fun toDomain(): MealWithFood = MealWithFood(
        entry = entry.toDomain(),
        food = food.toDomain(),
    )
}
