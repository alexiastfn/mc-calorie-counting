package mobile.caloriecounter.data.remote.off

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OpenFoodFactsDataSourceTest {

    private lateinit var server: MockWebServer
    private lateinit var dataSource: OpenFoodFactsDataSource

    private val nutellaJson = """
        {
          "code": "3017620422003",
          "product_name": "Nutella",
          "brands": "Ferrero",
          "nutriments": { "energy-kcal_100g": 539, "proteins_100g": 6.3, "carbohydrates_100g": 57.5, "fat_100g": 30.9 },
          "image_front_url": "https://images.openfoodfacts.org/nutella.jpg"
        }
    """.trimIndent()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        dataSource = OpenFoodFactsDataSource(
            api = OpenFoodFactsClient.create(baseUrl = server.url("/").toString(), userAgent = "TestAgent/1.0"),
            searchUrl = server.url("/search").toString(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `search sends the user agent, the query and the fields filter`() = runTest {
        server.enqueue(json("""{ "count": 1, "hits": [$nutellaJson] }"""))

        val foods = dataSource.search("  nutella ").getOrThrow()

        val request = server.takeRequest()
        assertEquals("TestAgent/1.0", request.getHeader("User-Agent"))
        assertEquals("/search", request.requestUrl!!.encodedPath)
        assertEquals("nutella", request.requestUrl!!.queryParameter("q"))
        assertEquals("20", request.requestUrl!!.queryParameter("page_size"))
        assertEquals(OpenFoodFactsApi.PRODUCT_FIELDS, request.requestUrl!!.queryParameter("fields"))
        assertEquals(listOf("Nutella"), foods.map { it.name })
    }

    @Test
    fun `search skips products without a name`() = runTest {
        server.enqueue(json("""{ "count": 2, "hits": [$nutellaJson, { "code": "2" }] }"""))

        assertEquals(1, dataSource.search("nut").getOrThrow().size)
    }

    @Test
    fun `search accepts brands as an array with a language prefix`() = runTest {
        server.enqueue(
            json("""{ "count": 1, "hits": [{ "code": "0012970425035", "product_name": "Nutella", "brands": ["xx:nutella", "Ferrero"] }] }"""),
        )

        assertEquals("nutella", dataSource.search("nutella").getOrThrow().single().brand)
    }

    @Test
    fun `search with no hits is an empty success`() = runTest {
        server.enqueue(json("""{ "count": 0, "hits": [] }"""))

        assertTrue(dataSource.search("zzzz").getOrThrow().isEmpty())
    }

    @Test
    fun `barcode lookup returns the product`() = runTest {
        server.enqueue(json("""{ "status": 1, "product": $nutellaJson }"""))

        val food = dataSource.byBarcode("3017620422003").getOrThrow()

        assertEquals("/api/v2/product/3017620422003", server.takeRequest().requestUrl!!.encodedPath)
        assertEquals("Nutella", food!!.name)
    }

    @Test
    fun `unknown barcode is a success with no food`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(404).setBody("""{ "status": 0, "status_verbose": "product not found" }"""),
        )

        assertNull(dataSource.byBarcode("0000000000000").getOrThrow())
    }

    @Test
    fun `unknown barcode answered with status 0 is a success with no food`() = runTest {
        server.enqueue(json("""{ "code": "0000000000017", "status": 0, "status_verbose": "product not found" }"""))

        assertNull(dataSource.byBarcode("0000000000017").getOrThrow())
    }

    @Test
    fun `429 is reported as rate limited`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))

        val error = dataSource.search("nutella").exceptionOrNull()

        assertTrue(error is OpenFoodFactsException.RateLimited)
    }

    @Test
    fun `503 is reported as unavailable`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))

        assertTrue(dataSource.search("nutella").exceptionOrNull() is OpenFoodFactsException.Unavailable)
    }

    @Test
    fun `malformed body is reported as a bad response`() = runTest {
        server.enqueue(json("<html>maintenance</html>"))

        assertTrue(dataSource.search("nutella").exceptionOrNull() is OpenFoodFactsException.BadResponse)
    }

    @Test
    fun `no connection is reported as unavailable`() = runTest {
        server.shutdown()

        assertTrue(dataSource.search("nutella").exceptionOrNull() is OpenFoodFactsException.Unavailable)
    }

    private fun json(body: String) =
        MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(body)
}
