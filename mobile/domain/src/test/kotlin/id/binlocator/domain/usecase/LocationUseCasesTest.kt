package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.RackDraft
import id.binlocator.domain.model.ZoneDraft
import id.binlocator.domain.repository.FakeMapRepository
import id.binlocator.domain.repository.FakeRackRepository
import id.binlocator.domain.repository.FakeZoneRepository
import id.binlocator.domain.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LocationUseCasesTest {

    private val zones = FakeZoneRepository()
    private val racks = FakeRackRepository()
    private val map = FakeMapRepository()

    @Test
    fun `simpan zona mengubah kode ke huruf besar dan membuang cache denah`() = runTest {
        SaveZoneUseCase(zones, map)(null, ZoneDraft(" a ", " Kering ", GridArea(0, 0, 2, 2)))

        assertEquals(ZoneDraft("A", "Kering", GridArea(0, 0, 2, 2)), zones.createCalls.single())
        assertEquals(1, map.invalidateCalls)
    }

    @Test
    fun `simpan zona gagal tidak membuang cache denah`() = runTest {
        zones.saveResult = DomainResult.Failure(DomainError.Conflict("GRID_CONFLICT", "Area zona bertumpuk dengan zona B"))
        SaveZoneUseCase(zones, map)(1, ZoneDraft("A", "Kering", GridArea(0, 0, 2, 2)))
        assertEquals(0, map.invalidateCalls)
    }

    @Test
    fun `hapus zona IN_USE tidak membuang cache, sukses membuang`() = runTest {
        zones.deleteResult = DomainResult.Failure(DomainError.Conflict("IN_USE", "Zona masih memiliki 4 rak."))
        DeleteZoneUseCase(zones, map)(1)
        assertEquals(0, map.invalidateCalls)

        zones.deleteResult = DomainResult.Success(Unit)
        DeleteZoneUseCase(zones, map)(1)
        assertEquals(1, map.invalidateCalls)
    }

    @Test
    fun `simpan dan hapus rak membuang cache denah`() = runTest {
        SaveRackUseCase(racks, map)(5, RackDraft(1, " 3a ", 2, 1))
        DeleteRackUseCase(racks, map)(6)

        assertEquals(5L to RackDraft(1, "3A", 2, 1), racks.updateCalls.single())
        assertEquals(2, map.invalidateCalls)
    }

    @Test
    fun `GetZone mencari dari daftar dan NotFound bila tidak ada`() = runTest {
        assertEquals(DomainResult.Success(TestData.zoneB), GetZoneUseCase(zones)(2))
        assertEquals(DomainResult.Failure(DomainError.NotFound("Zona tidak ditemukan")), GetZoneUseCase(zones)(99))
    }

    @Test
    fun `GetRack mencari dari daftar dan NotFound bila tidak ada`() = runTest {
        assertEquals(DomainResult.Success(TestData.rackA04), GetRackUseCase(racks)(6))
        assertEquals(DomainResult.Failure(DomainError.NotFound("Rak tidak ditemukan")), GetRackUseCase(racks)(99))
    }
}
