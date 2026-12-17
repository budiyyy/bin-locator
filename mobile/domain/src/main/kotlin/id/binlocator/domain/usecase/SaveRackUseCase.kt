package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Rack
import id.binlocator.domain.model.RackDraft
import id.binlocator.domain.repository.MapRepository
import id.binlocator.domain.repository.RackRepository
import javax.inject.Inject

/** Tambah/ubah rak. Kode disimpan huruf besar; cache denah dibuang bila berhasil. */
class SaveRackUseCase @Inject constructor(
    private val repository: RackRepository,
    private val mapRepository: MapRepository,
) {
    suspend operator fun invoke(id: Long?, draft: RackDraft): DomainResult<Rack> {
        val clean = draft.copy(code = draft.code.trim().uppercase())
        val result = if (id == null) repository.create(clean) else repository.update(id, clean)
        if (result is DomainResult.Success) mapRepository.invalidate()
        return result
    }
}
