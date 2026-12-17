package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Rack
import id.binlocator.domain.repository.RackRepository
import javax.inject.Inject

class ListRacksUseCase @Inject constructor(
    private val repository: RackRepository,
) {
    suspend operator fun invoke(zoneId: Long? = null): DomainResult<List<Rack>> = repository.list(zoneId)
}
