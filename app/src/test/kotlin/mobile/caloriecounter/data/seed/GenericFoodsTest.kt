package mobile.caloriecounter.data.seed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class GenericFoodsTest {

    private val foods = GenericFoods.parse(File("src/main/assets/${GenericFoods.ASSET_NAME}").readText())

    @Test
    fun `asset parses into foods with unique generic ids`() {
        assertTrue(foods.size >= 20)
        assertEquals(foods.size, foods.map { it.id }.toSet().size)
        assertTrue(foods.all { it.id.startsWith("generic-") && it.name.isNotBlank() })
    }

    @Test
    fun `every food has complete nutrition and no brand or image`() {
        foods.forEach {
            assertTrue(it.id, it.kcalPer100g != null && it.proteinPer100g != null)
            assertTrue(it.id, it.carbsPer100g != null && it.fatPer100g != null)
            assertTrue(it.id, it.brand == null && it.imageUrl == null)
        }
    }

    @Test
    fun `kcal roughly matches the macros`() {
        foods.forEach {
            val fromMacros = 4 * it.proteinPer100g!! + 4 * it.carbsPer100g!! + 9 * it.fatPer100g!!
            val kcal = it.kcalPer100g!!
            assertTrue("${it.id}: $kcal kcal vs $fromMacros from macros", abs(fromMacros - kcal) <= maxOf(0.25 * kcal, 10.0))
        }
    }
}
