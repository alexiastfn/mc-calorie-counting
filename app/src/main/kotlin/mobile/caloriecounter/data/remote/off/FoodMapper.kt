package mobile.caloriecounter.data.remote.off

import mobile.caloriecounter.domain.Food

object FoodMapper {

    private const val KJ_PER_KCAL = 4.184
    private val kcalRange = 0.0..900.0
    private val gramsRange = 0.0..100.0
    private val languagePrefix = Regex("^[a-z]{2}:")

    fun toFood(dto: ProductDto): Food? {
        val code = dto.code?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val name = dto.productName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val nutriments = dto.nutriments
        val kcal = nutriments?.energyKcal100g ?: nutriments?.energyKj100g?.let { it / KJ_PER_KCAL }
        return Food(
            id = code,
            name = name,
            brand = dto.brands?.split(',')
                ?.map { it.trim().replace(languagePrefix, "").trim() }
                ?.firstOrNull { it.isNotEmpty() },
            kcalPer100g = kcal?.takeIf { it in kcalRange },
            proteinPer100g = nutriments?.proteins100g?.takeIf { it in gramsRange },
            carbsPer100g = nutriments?.carbohydrates100g?.takeIf { it in gramsRange },
            fatPer100g = nutriments?.fat100g?.takeIf { it in gramsRange },
            imageUrl = dto.imageFrontUrl?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    fun toFoods(products: List<ProductDto>): List<Food> =
        products.mapNotNull(::toFood).distinctBy { it.id }
}
