package mobile.caloriecounter.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import mobile.caloriecounter.domain.Food
import java.time.Instant

enum class FoodSource {
    OFF,
    MANUAL,
    RECOGNIZED,
}

@Entity(tableName = "food_items")
data class FoodItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val brand: String?,
    val kcalPer100g: Double?,
    val proteinPer100g: Double?,
    val carbsPer100g: Double?,
    val fatPer100g: Double?,
    val imageUrl: String?,
    val source: FoodSource,
    val lastFetchedAt: Instant,
) {
    fun toDomain(): Food = Food(
        id = id,
        name = name,
        brand = brand,
        kcalPer100g = kcalPer100g,
        proteinPer100g = proteinPer100g,
        carbsPer100g = carbsPer100g,
        fatPer100g = fatPer100g,
        imageUrl = imageUrl,
    )
}

fun Food.toEntity(source: FoodSource, lastFetchedAt: Instant): FoodItemEntity = FoodItemEntity(
    id = id,
    name = name,
    brand = brand,
    kcalPer100g = kcalPer100g,
    proteinPer100g = proteinPer100g,
    carbsPer100g = carbsPer100g,
    fatPer100g = fatPer100g,
    imageUrl = imageUrl,
    source = source,
    lastFetchedAt = lastFetchedAt,
)
