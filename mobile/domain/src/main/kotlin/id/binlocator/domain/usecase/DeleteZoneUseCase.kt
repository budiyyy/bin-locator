package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.repository.MapRepository
import id.binlocator.domain.repository.ZoneRepository
import javax.inject.Inject

class DeleteZoneUseCase @Inject constructor(
    private val repository: ZoneRepository,
    private val mapRepository: MapRepository,
) {
    suspend operator fun invoke(id: Long): DomainResult<Unit> {
        val result = repository.delete(id)
        if (result is DomainResult.Success) mapRepository.invalidate()
        return result
    }
}
