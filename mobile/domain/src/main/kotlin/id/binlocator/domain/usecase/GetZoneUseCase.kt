package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Zone
import id.binlocator.domain.repository.ZoneRepository
import javax.inject.Inject

/** API tidak punya `GET /zones/{id}`, jadi zona dicari dari daftar. */
class GetZoneUseCase @Inject constructor(
    private val repository: ZoneRepository,
) {
    suspend operator fun invoke(id: Long): DomainResult<Zone> = when (val r = repository.list()) {
        is DomainResult.Success -> r.value.firstOrNull { it.id == id }
            ?.let { DomainResult.Success(it) }
            ?: DomainResult.Failure(DomainError.NotFound("Zona tidak ditemukan"))
        is DomainResult.Failure -> r
    }
}
