package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Zone
import id.binlocator.domain.repository.ZoneRepository
import javax.inject.Inject

class ListZonesUseCase @Inject constructor(
    private val repository: ZoneRepository,
) {
    suspend operator fun invoke(): DomainResult<List<Zone>> = repository.list()
}
