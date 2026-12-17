package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Rack
import id.binlocator.domain.repository.RackRepository
import javax.inject.Inject

/** API tidak punya `GET /racks/{id}`, jadi rak dicari dari daftar. */
class GetRackUseCase @Inject constructor(
    private val repository: RackRepository,
) {
    suspend operator fun invoke(id: Long): DomainResult<Rack> = when (val r = repository.list()) {
        is DomainResult.Success -> r.value.firstOrNull { it.id == id }
            ?.let { DomainResult.Success(it) }
            ?: DomainResult.Failure(DomainError.NotFound("Rak tidak ditemukan"))
        is DomainResult.Failure -> r
    }
}
