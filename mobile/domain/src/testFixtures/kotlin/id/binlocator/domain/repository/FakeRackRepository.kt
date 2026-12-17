package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Rack
import id.binlocator.domain.model.RackDraft
import id.binlocator.domain.testing.TestData

class FakeRackRepository : RackRepository {
    var racks: List<Rack> = listOf(TestData.rackA03, TestData.rackA04, TestData.rackB01)
    var listError: DomainResult.Failure? = null
    var saveResult: DomainResult<Rack> = DomainResult.Success(TestData.rackA03)
    var deleteResult: DomainResult<Unit> = DomainResult.Success(Unit)

    val listCalls = mutableListOf<Long?>()
    val createCalls = mutableListOf<RackDraft>()
    val updateCalls = mutableListOf<Pair<Long, RackDraft>>()
    val deleteCalls = mutableListOf<Long>()

    override suspend fun list(zoneId: Long?): DomainResult<List<Rack>> {
        listCalls += zoneId
        listError?.let { return it }
        return DomainResult.Success(racks.filter { zoneId == null || it.zone.id == zoneId })
    }

    override suspend fun create(draft: RackDraft): DomainResult<Rack> {
        createCalls += draft
        return saveResult
    }

    override suspend fun update(id: Long, draft: RackDraft): DomainResult<Rack> {
        updateCalls += id to draft
        return saveResult
    }

    override suspend fun delete(id: Long): DomainResult<Unit> {
        deleteCalls += id
        return deleteResult
    }
}
