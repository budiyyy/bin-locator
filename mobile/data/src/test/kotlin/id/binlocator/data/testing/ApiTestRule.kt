package id.binlocator.data.testing

import id.binlocator.data.remote.ApiFactory
import id.binlocator.data.remote.BinLocatorApi
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.rules.ExternalResource

/** MockWebServer + BinLocatorApi asli untuk test repository. */
class ApiTestRule(private val extraInterceptors: () -> List<Interceptor> = { emptyList() }) : ExternalResource() {
    lateinit var server: MockWebServer
    lateinit var api: BinLocatorApi

    override fun before() {
        server = MockWebServer().apply { start() }
        val client = OkHttpClient.Builder().apply { extraInterceptors().forEach { addInterceptor(it) } }.build()
        api = ApiFactory.create(server.url("/api/v1/").toString(), client)
    }

    override fun after() = server.shutdown()

    fun enqueue(code: Int, body: String = "") {
        server.enqueue(MockResponse().setResponseCode(code).setBody(body).setHeader("Content-Type", "application/json"))
    }
}

object Json {
    const val LOCATION = """{"code":"A-03-2","zone":{"id":1,"code":"A","name":"Makanan Kering"},"rack":{"id":5,"code":"03"},"level":2}"""
    const val ITEM = """{"id":12,"sku":"MKN-0012","name":"Mi Instan Goreng 85g","barcode":"8991234567890","location":$LOCATION,"created_at":"2026-12-16T08:30:00Z","updated_at":"2026-12-16T08:30:00Z"}"""
    const val USER = """{"id":2,"username":"picker01","name":"Siti","role":"picker","is_active":true,"created_at":"2026-12-16T08:30:00Z","updated_at":"2026-12-16T08:30:00Z"}"""
}
