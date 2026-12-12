package mobile.caloriecounter.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import mobile.caloriecounter.data.local.FoodDao
import mobile.caloriecounter.data.local.FoodItemEntity
import mobile.caloriecounter.data.local.FoodSource
import mobile.caloriecounter.data.remote.off.OpenFoodFactsClient
import mobile.caloriecounter.data.remote.off.OpenFoodFactsDataSource
import mobile.caloriecounter.data.remote.off.OpenFoodFactsException
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime

class OfflineFirstFoodRepositoryTest {

    private val now = Instant.parse("2026-12-12T10:00:00Z")
    private val nowLocal = LocalDateTime.of(2026, 12, 12, 11, 0)
    private val longAgo = now.minus(Duration.ofDays(10))

    private lateinit var server: MockWebServer
    private lateinit var dao: FakeFoodDao
    private lateinit var repository: OfflineFirstFoodRepository
    private val pauses = mutableListOf<Duration>()

    private val banana = food("manual-banana", "Banana", FoodSource.MANUAL, now)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        dao = FakeFoodDao(listOf(banana))
        repository = OfflineFirstFoodRepository(
            foodDao = dao,
            openFoodFacts = OpenFoodFactsDataSource(
                api = OpenFoodFactsClient.create(baseUrl = server.url("/").toString(), userAgent = "Test/1.0"),
                searchUrl = server.url("/search").toString(),
            ),
            nowInstant = { now },
            nowLocal = { nowLocal },
            pause = { pauses += it },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `search reads Room without touching the network`() = runTest {
        val results = repository.search("ban").first()

        assertEquals(listOf("Banana"), results.map { it.name })
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `refreshSearch upserts results into Room as OFF foods`() = runTest {
        server.enqueue(json("""{ "count": 1, "hits": [${product("3017620422003", "Nutella", 539.0)}] }"""))

        assertTrue(repository.refreshSearch("nutella").isSuccess)

        val stored = dao.foods.value.single { it.id == "3017620422003" }
        assertEquals(FoodSource.OFF, stored.source)
        assertEquals(now, stored.lastFetchedAt)
        assertEquals(listOf("Nutella"), repository.search("nut").first().map { it.name })
    }

    @Test
    fun `offline refresh fails and keeps the cached foods`() = runTest {
        server.shutdown()

        val result = repository.refreshSearch("banana")

        assertTrue(result.exceptionOrNull() is OpenFoodFactsException.Unavailable)
        assertEquals(listOf("Banana"), repository.search("banana").first().map { it.name })
    }

    @Test
    fun `rate limit fails and keeps the cached foods`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))

        val result = repository.refreshSearch("banana")

        assertTrue(result.exceptionOrNull() is OpenFoodFactsException.RateLimited)
        assertEquals(listOf(banana), dao.foods.value)
    }

    @Test
    fun `observeFood maps the Room row`() = runTest {
        assertEquals("Banana", repository.observeFood("manual-banana").first()!!.name)
        assertNull(repository.observeFood("missing").first())
    }

    @Test
    fun `byBarcode stores the product and an unknown barcode stores nothing`() = runTest {
        server.enqueue(json("""{ "status": 1, "product": ${product("111", "Yogurt", 60.0)} }"""))
        server.enqueue(json("""{ "status": 0 }"""))

        assertEquals("Yogurt", repository.byBarcode("111").getOrThrow()!!.name)
        assertNull(repository.byBarcode("222").getOrThrow())
        assertEquals(setOf("manual-banana", "111"), dao.foods.value.map { it.id }.toSet())
    }

    @Test
    fun `refreshStale re-fetches stale logged foods, paces lookups and evicts old unused results`() = runTest {
        val loggedA = food("100", "Old name A", FoodSource.OFF, longAgo)
        val loggedB = food("200", "Old name B", FoodSource.OFF, longAgo)
        val unusedOld = food("300", "Old search result", FoodSource.OFF, now.minus(Duration.ofDays(120)))
        dao.foods.value = listOf(banana, loggedA, loggedB, unusedOld)
        dao.loggedFoodIds = setOf("100", "200")
        server.enqueue(json("""{ "status": 1, "product": ${product("100", "New name A", 100.0)} }"""))
        server.enqueue(json("""{ "status": 1, "product": ${product("200", "New name B", 200.0)} }"""))

        val result = repository.refreshStale(Duration.ofDays(7))

        assertTrue(result.isSuccess)
        assertEquals(listOf("/api/v2/product/100", "/api/v2/product/200"), takePaths(2))
        assertEquals(listOf(OfflineFirstFoodRepository.BARCODE_LOOKUP_INTERVAL), pauses)
        val byId = dao.foods.value.associateBy { it.id }
        assertEquals("New name A", byId.getValue("100").name)
        assertEquals(now, byId.getValue("200").lastFetchedAt)
        assertNull(byId["300"])
        assertNotNull(byId["manual-banana"])
        assertEquals(nowLocal.minusDays(30), dao.lastLoggedSince)
        assertEquals(OfflineFirstFoodRepository.MAX_REFRESH_PER_RUN, dao.lastLimit)
    }

    @Test
    fun `refreshStale stops at the rate limit but still evicts and reports failure`() = runTest {
        val loggedA = food("100", "A", FoodSource.OFF, longAgo)
        val loggedB = food("200", "B", FoodSource.OFF, longAgo)
        val unusedOld = food("300", "Old", FoodSource.OFF, now.minus(Duration.ofDays(120)))
        dao.foods.value = listOf(loggedA, loggedB, unusedOld)
        dao.loggedFoodIds = setOf("100", "200")
        server.enqueue(MockResponse().setResponseCode(429))

        val result = repository.refreshStale(Duration.ofDays(7))

        assertTrue(result.exceptionOrNull() is OpenFoodFactsException.RateLimited)
        assertEquals(1, server.requestCount)
        assertEquals(longAgo, dao.foods.value.single { it.id == "100" }.lastFetchedAt)
        assertNull(dao.foods.value.find { it.id == "300" })
    }

    @Test
    fun `refreshStale skips a product that no longer exists`() = runTest {
        val logged = food("100", "Kept", FoodSource.OFF, longAgo)
        dao.foods.value = listOf(logged)
        dao.loggedFoodIds = setOf("100")
        server.enqueue(MockResponse().setResponseCode(404))

        assertTrue(repository.refreshStale(Duration.ofDays(7)).isSuccess)
        assertEquals(logged, dao.foods.value.single())
    }

    private fun takePaths(count: Int): List<String> =
        List(count) { server.takeRequest().requestUrl!!.encodedPath }

    private fun food(id: String, name: String, source: FoodSource, fetchedAt: Instant) = FoodItemEntity(
        id = id,
        name = name,
        brand = null,
        kcalPer100g = 100.0,
        proteinPer100g = null,
        carbsPer100g = null,
        fatPer100g = null,
        imageUrl = null,
        source = source,
        lastFetchedAt = fetchedAt,
    )

    private fun product(code: String, name: String, kcal: Double) =
        """{ "code": "$code", "product_name": "$name", "nutriments": { "energy-kcal_100g": $kcal } }"""

    private fun json(body: String) =
        MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(body)

    private class FakeFoodDao(initial: List<FoodItemEntity>) : FoodDao {
        val foods = MutableStateFlow(initial)
        var loggedFoodIds: Set<String> = emptySet()
        var lastLoggedSince: LocalDateTime? = null
        var lastLimit: Int? = null

        override fun searchFoods(query: String): Flow<List<FoodItemEntity>> = foods.map { all ->
            val q = query.trim()
            all.filter {
                q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.brand?.contains(q, ignoreCase = true) == true
            }.sortedBy { it.name.lowercase() }
        }

        override fun observeFood(id: String): Flow<FoodItemEntity?> = foods.map { all -> all.find { it.id == id } }

        override suspend fun upsertFoods(foods: List<FoodItemEntity>) = foods.forEach { upsertFood(it) }

        override suspend fun upsertFood(food: FoodItemEntity) {
            foods.update { all -> all.filterNot { it.id == food.id } + food }
        }

        override suspend fun staleFoods(olderThan: Instant): List<FoodItemEntity> =
            foods.value.filter { it.source == FoodSource.OFF && it.lastFetchedAt < olderThan }

        override suspend fun staleLoggedFoods(
            olderThan: Instant,
            loggedSince: LocalDateTime,
            limit: Int,
        ): List<FoodItemEntity> {
            lastLoggedSince = loggedSince
            lastLimit = limit
            return staleFoods(olderThan).filter { it.id in loggedFoodIds }.sortedBy { it.lastFetchedAt }.take(limit)
        }

        override suspend fun deleteUnusedOlderThan(olderThan: Instant): Int {
            val evicted = foods.value.filter {
                it.source == FoodSource.OFF && it.lastFetchedAt < olderThan && it.id !in loggedFoodIds
            }
            foods.update { all -> all - evicted.toSet() }
            return evicted.size
        }

        override suspend fun count(): Int = foods.value.size
    }
}
