package mobile.caloriecounter.data.remote.off

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}")
    suspend fun product(
        @Path("barcode") barcode: String,
        @Query("fields") fields: String = PRODUCT_FIELDS,
    ): ProductResponseDto

    @GET
    suspend fun search(
        @Url url: String,
        @Query("q") query: String,
        @Query("page_size") pageSize: Int = SEARCH_PAGE_SIZE,
        @Query("fields") fields: String = PRODUCT_FIELDS,
    ): SearchResponseDto

    companion object {
        const val SEARCH_URL = "https://search.openfoodfacts.org/search"
        const val PRODUCT_FIELDS = "code,product_name,brands,nutriments,image_front_url"
        const val SEARCH_PAGE_SIZE = 20
    }
}
