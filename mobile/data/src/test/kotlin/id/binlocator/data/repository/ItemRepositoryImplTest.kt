package id.binlocator.data.repository

import id.binlocator.data.testing.ApiTestRule
import id.binlocator.data.testing.Json
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.ItemDraft
import id.binlocator.domain.model.ItemFilter
import id.binlocator.domain.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ItemRepositoryImplTest {

    @get:Rule
    val rule = ApiTestRule()

    private val repo by lazy { ItemRepositoryImpl(rule.api) }

    @Test
    fun `search memetakan Item dan mengirim q serta limit`() = runTest {
        rule.enqueue(200, """{"data":[${Json.ITEM.dropLast(1)},"score":90}]}""")

        val result = repo.search("mi goreng", 20)

        assertEquals(DomainResult.Success(listOf(TestData.mieGoreng)), result)
        val req = rule.server.takeRequest()
        assertEquals("/api/v1/items/search?q=mi%20goreng&limit=20", req.path)
    }

    @Test
    fun `barcode di-URL-encode dan 404 menjadi NotFound`() = runTest {
        rule.enqueue(404, """{"error":{"code":"NOT_FOUND","message":"Barang dengan barcode A/B 1 tidak ditemukan"}}""")

        val result = repo.getByBarcode("A/B 1")

        assertEquals(DomainResult.Failure(DomainError.NotFound("Barang dengan barcode A/B 1 tidak ditemukan")), result)
        assertEquals("/api/v1/items/by-barcode/A%2FB%201", rule.server.takeRequest().path)
    }

    @Test
    fun `list membaca meta dan melewatkan filter kosong`() = runTest {
        rule.enqueue(200, """{"data":[${Json.ITEM}],"meta":{"page":2,"per_page":50,"total":51}}""")

        val page = (repo.list(ItemFilter(query = "", zoneId = 1), 2, 50) as DomainResult.Success).value

        assertEquals(listOf(TestData.mieGoreng), page.items)
        assertEquals(false, page.hasMore)
        assertEquals("/api/v1/items?zone_id=1&page=2&per_page=50", rule.server.takeRequest().path)
    }

    @Test
    fun `create mengirim body snake_case dan 409 DUPLICATE membawa fields`() = runTest {
        rule.enqueue(
            409,
            """{"error":{"code":"DUPLICATE","message":"SKU sudah dipakai","fields":{"sku":"SKU sudah dipakai"}}}""",
        )

        val result = repo.create(ItemDraft("MKN-0012", "Mi", "899", rackId = 5, level = 2))

        assertEquals(
            DomainResult.Failure(DomainError.Conflict("DUPLICATE", "SKU sudah dipakai", mapOf("sku" to "SKU sudah dipakai"))),
            result,
        )
        val body = rule.server.takeRequest().body.readUtf8()
        assertEquals("""{"sku":"MKN-0012","name":"Mi","barcode":"899","rack_id":5,"level":2}""", body)
    }

    @Test
    fun `delete 204 sukses tanpa body`() = runTest {
        rule.enqueue(204)
        assertEquals(DomainResult.Success(Unit), repo.delete(12))
        val req = rule.server.takeRequest()
        assertEquals("DELETE", req.method)
        assertTrue(req.path!!.endsWith("/items/12"))
    }
}
