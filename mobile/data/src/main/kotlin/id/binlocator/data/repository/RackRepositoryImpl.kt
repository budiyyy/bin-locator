package id.binlocator.data.repository

import id.binlocator.data.mapper.toDomain
import id.binlocator.data.mapper.toRequestDto
import id.binlocator.data.remote.BinLocatorApi
import id.binlocator.data.remote.safeApiCall
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Rack
import id.binlocator.domain.model.RackDraft
import id.binlocator.domain.repository.RackRepository
import javax.inject.Inject

class RackRepositoryImpl @Inject constructor(
    private val api: BinLocatorApi,
) : RackRepository {

    override suspend fun list(zoneId: Long?): DomainResult<List<Rack>> = safeApiCall {
        api.getRacks(zoneId).data.map { it.toDomain() }
    }

    override suspend fun create(draft: RackDraft): DomainResult<Rack> = safeApiCall {
        api.createRack(draft.toRequestDto()).data.toDomain()
    }

    override suspend fun update(id: Long, draft: RackDraft): DomainResult<Rack> = safeApiCall {
        api.updateRack(id, draft.toRequestDto()).data.toDomain()
    }

    override suspend fun delete(id: Long): DomainResult<Unit> = safeApiCall { api.deleteRack(id) }
}
