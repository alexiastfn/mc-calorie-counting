package mobile.caloriecounter.data.remote.off

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}")
    suspend fun product(
        @Path("barcode") barcode: String,
        @Query("fields") fields: String = PRODUCT_FIELDS,
    ): ProductResponseDto

    @GET("cgi/search.pl")
    suspend fun search(
        @Query("search_terms") terms: String,
        @Query("search_simple") searchSimple: Int = 1,
        @Query("action") action: String = "process",
        @Query("json") json: Int = 1,
        @Query("page_size") pageSize: Int = SEARCH_PAGE_SIZE,
        @Query("fields") fields: String = PRODUCT_FIELDS,
    ): SearchResponseDto

    companion object {
        const val PRODUCT_FIELDS = "code,product_name,brands,nutriments,image_front_url"
        const val SEARCH_PAGE_SIZE = 20
    }
}
