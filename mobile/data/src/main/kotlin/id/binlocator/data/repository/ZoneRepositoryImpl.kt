package id.binlocator.data.repository

import id.binlocator.data.mapper.toDomain
import id.binlocator.data.mapper.toRequestDto
import id.binlocator.data.remote.BinLocatorApi
import id.binlocator.data.remote.safeApiCall
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Zone
import id.binlocator.domain.model.ZoneDraft
import id.binlocator.domain.repository.ZoneRepository
import javax.inject.Inject

class ZoneRepositoryImpl @Inject constructor(
    private val api: BinLocatorApi,
) : ZoneRepository {

    override suspend fun list(): DomainResult<List<Zone>> = safeApiCall { api.getZones().data.map { it.toDomain() } }

    override suspend fun create(draft: ZoneDraft): DomainResult<Zone> = safeApiCall {
        api.createZone(draft.toRequestDto()).data.toDomain()
    }

    override suspend fun update(id: Long, draft: ZoneDraft): DomainResult<Zone> = safeApiCall {
        api.updateZone(id, draft.toRequestDto()).data.toDomain()
    }

    override suspend fun delete(id: Long): DomainResult<Unit> = safeApiCall { api.deleteZone(id) }
}
