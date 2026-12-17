package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.repository.MapRepository
import javax.inject.Inject

class GetMapUseCase @Inject constructor(
    private val repository: MapRepository,
) {
    suspend operator fun invoke(): DomainResult<MapLayout> = repository.getMap()
}
