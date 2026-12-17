package id.binlocator.data.remote

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ErrorMapperTest {

    private fun httpError(status: Int, body: String) = HttpException(
        Response.error<Any>(status, body.toResponseBody("application/json".toMediaType())),
    )

    private suspend fun failWith(e: Exception): DomainError =
        (safeApiCall<Unit> { throw e } as DomainResult.Failure).error

    @Test
    fun `sukses dibungkus Success`() = runTest {
        assertEquals(DomainResult.Success(1), safeApiCall { 1 })
    }

    @Test
    fun `IOException menjadi Network`() = runTest {
        assertEquals(DomainError.Network, failWith(IOException("timeout")))
    }

    @Test
    fun `400 membawa pesan dan fields`() = runTest {
        val body = """{"error":{"code":"VALIDATION_ERROR","message":"Data tidak valid","fields":{"sku":"SKU wajib diisi"}}}"""
        assertEquals(
            DomainError.Validation("Data tidak valid", mapOf("sku" to "SKU wajib diisi")),
            failWith(httpError(400, body)),
        )
    }

    @Test
    fun `401 INVALID_CREDENTIALS bukan sesi berakhir`() = runTest {
        val body = """{"error":{"code":"INVALID_CREDENTIALS","message":"Username atau password salah"}}"""
        assertEquals(DomainError.Validation("Username atau password salah"), failWith(httpError(401, body)))
    }

    @Test
    fun `401 lain menjadi Unauthenticated`() = runTest {
        val body = """{"error":{"code":"UNAUTHENTICATED","message":"Sesi berakhir"}}"""
        assertEquals(DomainError.Unauthenticated, failWith(httpError(401, body)))
    }

    @Test
    fun `409 membawa kode`() = runTest {
        val body = """{"error":{"code":"IN_USE","message":"Rak masih dipakai oleh 7 barang"}}"""
        assertEquals(DomainError.Conflict("IN_USE", "Rak masih dipakai oleh 7 barang"), failWith(httpError(409, body)))
    }

    @Test
    fun `500 dengan body rusak menjadi Server tanpa pesan`() = runTest {
        assertEquals(DomainError.Server(null), failWith(httpError(500, "<html>")))
    }
}
