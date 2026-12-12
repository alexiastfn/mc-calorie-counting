package mobile.caloriecounter.data.remote.off

import kotlinx.serialization.SerializationException
import mobile.caloriecounter.domain.Food
import retrofit2.HttpException
import java.io.IOException

sealed class OpenFoodFactsException(message: String, cause: Throwable? = null) : IOException(message, cause) {
    class RateLimited(cause: Throwable? = null) : OpenFoodFactsException("Open Food Facts rate limit reached", cause)
    class Unavailable(cause: Throwable? = null) : OpenFoodFactsException("Open Food Facts is unreachable", cause)
    class BadResponse(cause: Throwable? = null) : OpenFoodFactsException("Unexpected Open Food Facts response", cause)
}

class OpenFoodFactsDataSource(
    private val api: OpenFoodFactsApi,
    private val searchUrl: String = OpenFoodFactsApi.SEARCH_URL,
) {

    suspend fun search(query: String): Result<List<Food>> = call {
        FoodMapper.toFoods(api.search(url = searchUrl, query = query.trim()).hits)
    }

    suspend fun byBarcode(barcode: String): Result<Food?> = call {
        try {
            api.product(barcode.trim()).product?.let(FoodMapper::toFood)
        } catch (e: HttpException) {
            if (e.code() == HTTP_NOT_FOUND) null else throw e
        }
    }

    private suspend fun <T> call(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: HttpException) {
        Result.failure(
            when {
                e.code() == HTTP_TOO_MANY_REQUESTS -> OpenFoodFactsException.RateLimited(e)
                e.code() >= 500 -> OpenFoodFactsException.Unavailable(e)
                else -> OpenFoodFactsException.BadResponse(e)
            },
        )
    } catch (e: SerializationException) {
        Result.failure(OpenFoodFactsException.BadResponse(e))
    } catch (e: IOException) {
        Result.failure(OpenFoodFactsException.Unavailable(e))
    }

    private companion object {
        const val HTTP_NOT_FOUND = 404
        const val HTTP_TOO_MANY_REQUESTS = 429
    }
}
