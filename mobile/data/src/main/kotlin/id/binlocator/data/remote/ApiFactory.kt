package id.binlocator.data.remote

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Membuat [BinLocatorApi]; dipakai Hilt module di :app dan test MockWebServer. */
object ApiFactory {
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = true
    }

    fun create(baseUrl: String, client: OkHttpClient): BinLocatorApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(BinLocatorApi::class.java)
}
