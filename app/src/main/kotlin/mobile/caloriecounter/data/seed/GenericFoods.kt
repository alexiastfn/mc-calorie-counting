package mobile.caloriecounter.data.seed

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import mobile.caloriecounter.domain.Food

@Serializable
data class GenericFoodsFile(
    val source: String,
    val foods: List<GenericFood>,
)

@Serializable
data class GenericFood(
    val id: String,
    val name: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
)

object GenericFoods {
    const val ASSET_NAME = "generic_foods.json"

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<Food> =
        json.decodeFromString<GenericFoodsFile>(text).foods.map { it.toFood() }

    fun load(context: Context): List<Food> =
        context.assets.open(ASSET_NAME).bufferedReader().use { parse(it.readText()) }

    private fun GenericFood.toFood() = Food(
        id = id,
        name = name,
        brand = null,
        kcalPer100g = kcal,
        proteinPer100g = protein,
        carbsPer100g = carbs,
        fatPer100g = fat,
        imageUrl = null,
    )
}
