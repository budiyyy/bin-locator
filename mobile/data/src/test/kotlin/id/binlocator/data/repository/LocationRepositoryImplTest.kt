package id.binlocator.data.repository

import id.binlocator.data.testing.ApiTestRule
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.RackDraft
import id.binlocator.domain.model.ZoneDraft
import id.binlocator.domain.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LocationRepositoryImplTest {

    @get:Rule
    val rule = ApiTestRule()

    @Test
    fun `denah dipetakan dan disimpan di memori sampai invalidate`() = runTest {
        val body = """{"data":{"grid":{"cols":10,"rows":5},"zones":[
            {"id":1,"code":"A","name":"Makanan Kering","grid_x":0,"grid_y":0,"grid_w":6,"grid_h":5,
             "racks":[{"id":5,"code":"03","grid_x":2,"grid_y":1},{"id":6,"code":"04","grid_x":3,"grid_y":1}]},
            {"id":2,"code":"B","name":"Minuman","grid_x":6,"grid_y":0,"grid_w":4,"grid_h":5,
             "racks":[{"id":7,"code":"01","grid_x":7,"grid_y":2}]}]}}"""
        rule.enqueue(200, body)
        rule.enqueue(200, body)
        val repo = MapRepositoryImpl(rule.api)

        assertEquals(DomainResult.Success(TestData.map), repo.getMap())
        repo.getMap()
        assertEquals(1, rule.server.requestCount)

        repo.invalidate()
        repo.getMap()
        assertEquals(2, rule.server.requestCount)
    }

    @Test
    fun `denah gagal tidak disimpan`() = runTest {
        rule.enqueue(500, """{"error":{"code":"INTERNAL_ERROR","message":"Terjadi kesalahan pada server"}}""")
        val repo = MapRepositoryImpl(rule.api)
        assertEquals(DomainResult.Failure(DomainError.Server("Terjadi kesalahan pada server")), repo.getMap())
    }

    @Test
    fun `zona dipetakan dengan rack_count dan body request benar`() = runTest {
        rule.enqueue(201, """{"data":{"id":1,"code":"A","name":"Makanan Kering","grid_x":0,"grid_y":0,"grid_w":6,"grid_h":5,"rack_count":2,"created_at":"x","updated_at":"x"}}""")

        val result = ZoneRepositoryImpl(rule.api).create(ZoneDraft("A", "Makanan Kering", GridArea(0, 0, 6, 5)))

        assertEquals(DomainResult.Success(TestData.zoneA), result)
        assertEquals(
            """{"code":"A","name":"Makanan Kering","grid_x":0,"grid_y":0,"grid_w":6,"grid_h":5}""",
            rule.server.takeRequest().body.readUtf8(),
        )
    }

    @Test
    fun `rak dipetakan dan filter zone_id dikirim`() = runTest {
        rule.enqueue(200, """{"data":[{"id":5,"zone":{"id":1,"code":"A","name":"Makanan Kering"},"code":"03","grid_x":2,"grid_y":1,"item_count":2}]}""")

        val result = RackRepositoryImpl(rule.api).list(zoneId = 1)

        assertEquals(DomainResult.Success(listOf(TestData.rackA03)), result)
        assertEquals("/api/v1/racks?zone_id=1", rule.server.takeRequest().path)
    }

    @Test
    fun `hapus rak IN_USE menjadi Conflict`() = runTest {
        rule.enqueue(409, """{"error":{"code":"IN_USE","message":"Rak masih dipakai oleh 7 barang. Pindahkan barangnya dulu."}}""")
        val result = RackRepositoryImpl(rule.api).delete(5)
        assertEquals(
            DomainResult.Failure(DomainError.Conflict("IN_USE", "Rak masih dipakai oleh 7 barang. Pindahkan barangnya dulu.")),
            result,
        )
    }

    @Test
    fun `simpan rak mengirim zone_id`() = runTest {
        rule.enqueue(200, """{"data":{"id":5,"zone":{"id":1,"code":"A","name":"Makanan Kering"},"code":"03","grid_x":2,"grid_y":1,"item_count":2}}""")
        RackRepositoryImpl(rule.api).update(5, RackDraft(1, "03", 2, 1))
        val req = rule.server.takeRequest()
        assertEquals("PUT", req.method)
        assertEquals("""{"zone_id":1,"code":"03","grid_x":2,"grid_y":1}""", req.body.readUtf8())
    }
}
