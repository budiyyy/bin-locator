package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.testing.TestData

class FakeMapRepository : MapRepository {
    var mapResult: DomainResult<MapLayout> = DomainResult.Success(TestData.map)
    var getCalls = 0
        private set
    var invalidateCalls = 0
        private set

    override suspend fun getMap(): DomainResult<MapLayout> {
        getCalls++
        return mapResult
    }

    override fun invalidate() {
        invalidateCalls++
    }
}
