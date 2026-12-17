package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Zone
import id.binlocator.domain.model.ZoneDraft
import id.binlocator.domain.testing.TestData

class FakeZoneRepository : ZoneRepository {
    var listResult: DomainResult<List<Zone>> = DomainResult.Success(listOf(TestData.zoneA, TestData.zoneB))
    var saveResult: DomainResult<Zone> = DomainResult.Success(TestData.zoneA)
    var deleteResult: DomainResult<Unit> = DomainResult.Success(Unit)

    var listCalls = 0
        private set
    val createCalls = mutableListOf<ZoneDraft>()
    val updateCalls = mutableListOf<Pair<Long, ZoneDraft>>()
    val deleteCalls = mutableListOf<Long>()

    override suspend fun list(): DomainResult<List<Zone>> {
        listCalls++
        return listResult
    }

    override suspend fun create(draft: ZoneDraft): DomainResult<Zone> {
        createCalls += draft
        return saveResult
    }

    override suspend fun update(id: Long, draft: ZoneDraft): DomainResult<Zone> {
        updateCalls += id to draft
        return saveResult
    }

    override suspend fun delete(id: Long): DomainResult<Unit> {
        deleteCalls += id
        return deleteResult
    }
}
