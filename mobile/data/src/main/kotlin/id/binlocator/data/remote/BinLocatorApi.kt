package id.binlocator.data.remote

import id.binlocator.data.remote.dto.ItemDto
import id.binlocator.data.remote.dto.ItemRequestDto
import id.binlocator.data.remote.dto.LoginRequestDto
import id.binlocator.data.remote.dto.MapDto
import id.binlocator.data.remote.dto.PagedResponse
import id.binlocator.data.remote.dto.RackDto
import id.binlocator.data.remote.dto.RackRequestDto
import id.binlocator.data.remote.dto.SessionDto
import id.binlocator.data.remote.dto.UserCreateRequestDto
import id.binlocator.data.remote.dto.UserDto
import id.binlocator.data.remote.dto.UserUpdateRequestDto
import id.binlocator.data.remote.dto.ZoneDto
import id.binlocator.data.remote.dto.ZoneRequestDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Endpoint backend (docs/api-contract.md). Base URL: BuildConfig.API_BASE_URL (…/api/v1/).
 * Setiap method mengembalikan DataResponse<…Dto> dan dipanggil lewat safeApiCall di RepositoryImpl.
 */
interface BinLocatorApi {
    // scaffold:api — tambahkan method endpoint di bawah baris ini.

    // Auth (F1)
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): DataResponse<SessionDto>

    @POST("auth/logout")
    suspend fun logout()

    @GET("auth/me")
    suspend fun me(): DataResponse<UserDto>

    // Picker (F2–F5)
    @GET("items/search")
    suspend fun searchItems(@Query("q") query: String, @Query("limit") limit: Int): DataResponse<List<ItemDto>>

    @GET("items/by-barcode/{barcode}")
    suspend fun getItemByBarcode(@Path("barcode") barcode: String): DataResponse<ItemDto>

    @GET("items/{id}")
    suspend fun getItem(@Path("id") id: Long): DataResponse<ItemDto>

    @GET("map")
    suspend fun getMap(): DataResponse<MapDto>

    // Admin: barang (F6)
    @GET("items")
    suspend fun getItems(
        @Query("q") query: String?,
        @Query("zone_id") zoneId: Long?,
        @Query("rack_id") rackId: Long?,
        @Query("page") page: Int,
        @Query("per_page") perPage: Int,
    ): PagedResponse<ItemDto>

    @POST("items")
    suspend fun createItem(@Body body: ItemRequestDto): DataResponse<ItemDto>

    @PUT("items/{id}")
    suspend fun updateItem(@Path("id") id: Long, @Body body: ItemRequestDto): DataResponse<ItemDto>

    @DELETE("items/{id}")
    suspend fun deleteItem(@Path("id") id: Long)

    // Admin: zona & rak (F7)
    @GET("zones")
    suspend fun getZones(): DataResponse<List<ZoneDto>>

    @POST("zones")
    suspend fun createZone(@Body body: ZoneRequestDto): DataResponse<ZoneDto>

    @PUT("zones/{id}")
    suspend fun updateZone(@Path("id") id: Long, @Body body: ZoneRequestDto): DataResponse<ZoneDto>

    @DELETE("zones/{id}")
    suspend fun deleteZone(@Path("id") id: Long)

    @GET("racks")
    suspend fun getRacks(@Query("zone_id") zoneId: Long?): DataResponse<List<RackDto>>

    @POST("racks")
    suspend fun createRack(@Body body: RackRequestDto): DataResponse<RackDto>

    @PUT("racks/{id}")
    suspend fun updateRack(@Path("id") id: Long, @Body body: RackRequestDto): DataResponse<RackDto>

    @DELETE("racks/{id}")
    suspend fun deleteRack(@Path("id") id: Long)

    // Admin: pengguna (F8)
    @GET("users")
    suspend fun getUsers(@Query("is_active") isActive: Boolean?): DataResponse<List<UserDto>>

    @POST("users")
    suspend fun createUser(@Body body: UserCreateRequestDto): DataResponse<UserDto>

    @PUT("users/{id}")
    suspend fun updateUser(@Path("id") id: Long, @Body body: UserUpdateRequestDto): DataResponse<UserDto>
}
