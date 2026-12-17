package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Zone
import id.binlocator.domain.model.ZoneDraft

interface ZoneRepository {
    suspend fun list(): DomainResult<List<Zone>>
    suspend fun create(draft: ZoneDraft): DomainResult<Zone>
    suspend fun update(id: Long, draft: ZoneDraft): DomainResult<Zone>
    suspend fun delete(id: Long): DomainResult<Unit>
}
