package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.repository.MapRepository
import id.binlocator.domain.repository.RackRepository
import javax.inject.Inject

class DeleteRackUseCase @Inject constructor(
    private val repository: RackRepository,
    private val mapRepository: MapRepository,
) {
    suspend operator fun invoke(id: Long): DomainResult<Unit> {
        val result = repository.delete(id)
        if (result is DomainResult.Success) mapRepository.invalidate()
        return result
    }
}
