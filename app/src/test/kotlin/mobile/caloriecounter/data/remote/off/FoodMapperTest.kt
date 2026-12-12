package mobile.caloriecounter.data.remote.off

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoodMapperTest {

    private val nutella = ProductDto(
        code = "3017620422003",
        productName = "Nutella",
        brands = "Ferrero, Nutella",
        nutriments = NutrimentsDto(
            energyKcal100g = 539.0,
            proteins100g = 6.3,
            carbohydrates100g = 57.5,
            fat100g = 30.9,
        ),
        imageFrontUrl = "https://images.openfoodfacts.org/nutella.jpg",
    )

    @Test
    fun `full product maps every field`() {
        val food = FoodMapper.toFood(nutella)!!

        assertEquals("3017620422003", food.id)
        assertEquals("Nutella", food.name)
        assertEquals("Ferrero", food.brand)
        assertEquals(539.0, food.kcalPer100g!!, 1e-9)
        assertEquals(6.3, food.proteinPer100g!!, 1e-9)
        assertEquals(57.5, food.carbsPer100g!!, 1e-9)
        assertEquals(30.9, food.fatPer100g!!, 1e-9)
        assertEquals("https://images.openfoodfacts.org/nutella.jpg", food.imageUrl)
    }

    @Test
    fun `missing nutriments become null instead of failing`() {
        val food = FoodMapper.toFood(nutella.copy(nutriments = null))!!

        assertNull(food.kcalPer100g)
        assertNull(food.proteinPer100g)
        assertNull(food.carbsPer100g)
        assertNull(food.fatPer100g)
    }

    @Test
    fun `product without a name or code is skipped`() {
        assertNull(FoodMapper.toFood(nutella.copy(productName = null)))
        assertNull(FoodMapper.toFood(nutella.copy(productName = "  ")))
        assertNull(FoodMapper.toFood(nutella.copy(code = null)))
    }

    @Test
    fun `kcal falls back to kilojoules`() {
        val food = FoodMapper.toFood(
            nutella.copy(nutriments = NutrimentsDto(energyKj100g = 418.4)),
        )!!

        assertEquals(100.0, food.kcalPer100g!!, 1e-9)
    }

    @Test
    fun `impossible values are dropped`() {
        val food = FoodMapper.toFood(
            nutella.copy(
                nutriments = NutrimentsDto(
                    energyKcal100g = 5390.0,
                    proteins100g = -1.0,
                    carbohydrates100g = 157.0,
                    fat100g = 30.9,
                ),
            ),
        )!!

        assertNull(food.kcalPer100g)
        assertNull(food.proteinPer100g)
        assertNull(food.carbsPer100g)
        assertEquals(30.9, food.fatPer100g!!, 1e-9)
    }

    @Test
    fun `blank brand and image become null`() {
        val food = FoodMapper.toFood(nutella.copy(brands = " , ", imageFrontUrl = ""))!!

        assertNull(food.brand)
        assertNull(food.imageUrl)
    }

    @Test
    fun `language prefix is stripped from the brand`() {
        assertEquals("nutella", FoodMapper.toFood(nutella.copy(brands = "xx:nutella,Ferrero"))!!.brand)
    }

    @Test
    fun `brands given as a JSON string or array both decode`() {
        val fromString = OpenFoodFactsClient.json.decodeFromString<ProductDto>("""{ "brands": "Ferrero, Nutella" }""")
        val fromArray = OpenFoodFactsClient.json.decodeFromString<ProductDto>("""{ "brands": ["xx:nutella", "en:ferrero"] }""")
        val fromNull = OpenFoodFactsClient.json.decodeFromString<ProductDto>("""{ "brands": null }""")

        assertEquals("Ferrero, Nutella", fromString.brands)
        assertEquals("xx:nutella,en:ferrero", fromArray.brands)
        assertNull(fromNull.brands)
    }

    @Test
    fun `toFoods drops invalid products and duplicates`() {
        val foods = FoodMapper.toFoods(listOf(nutella, nutella.copy(productName = null), nutella))

        assertEquals(listOf("3017620422003"), foods.map { it.id })
    }

    @Test
    fun `nutriments given as strings, null or garbage are parsed leniently`() {
        val json = """
            {
              "code": "1",
              "product_name": "Test",
              "nutriments": {
                "energy-kcal_100g": "250",
                "proteins_100g": "10,5",
                "carbohydrates_100g": null,
                "fat_100g": "n/a",
                "sugars_100g": 12
              }
            }
        """.trimIndent()

        val food = FoodMapper.toFood(OpenFoodFactsClient.json.decodeFromString<ProductDto>(json))!!

        assertEquals(250.0, food.kcalPer100g!!, 1e-9)
        assertEquals(10.5, food.proteinPer100g!!, 1e-9)
        assertNull(food.carbsPer100g)
        assertNull(food.fatPer100g)
    }
}
