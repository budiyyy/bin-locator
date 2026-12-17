package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Rack
import id.binlocator.domain.model.RackDraft

interface RackRepository {
    suspend fun list(zoneId: Long? = null): DomainResult<List<Rack>>
    suspend fun create(draft: RackDraft): DomainResult<Rack>
    suspend fun update(id: Long, draft: RackDraft): DomainResult<Rack>
    suspend fun delete(id: Long): DomainResult<Unit>
}
