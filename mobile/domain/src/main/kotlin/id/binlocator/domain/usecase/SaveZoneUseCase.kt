package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Zone
import id.binlocator.domain.model.ZoneDraft
import id.binlocator.domain.repository.MapRepository
import id.binlocator.domain.repository.ZoneRepository
import javax.inject.Inject

/** Tambah/ubah zona. Kode disimpan huruf besar; cache denah dibuang bila berhasil (tech.md §4.6). */
class SaveZoneUseCase @Inject constructor(
    private val repository: ZoneRepository,
    private val mapRepository: MapRepository,
) {
    suspend operator fun invoke(id: Long?, draft: ZoneDraft): DomainResult<Zone> {
        val clean = draft.copy(code = draft.code.trim().uppercase(), name = draft.name.trim())
        val result = if (id == null) repository.create(clean) else repository.update(id, clean)
        if (result is DomainResult.Success) mapRepository.invalidate()
        return result
    }
}
