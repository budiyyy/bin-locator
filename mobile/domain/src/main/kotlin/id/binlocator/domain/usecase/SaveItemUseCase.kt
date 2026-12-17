package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.ItemDraft
import id.binlocator.domain.repository.ItemRepository
import javax.inject.Inject

/** Tambah ([id] null) atau ubah barang. Teks di-trim sebelum dikirim. */
class SaveItemUseCase @Inject constructor(
    private val repository: ItemRepository,
) {
    suspend operator fun invoke(id: Long?, draft: ItemDraft): DomainResult<Item> {
        val clean = draft.copy(sku = draft.sku.trim(), name = draft.name.trim(), barcode = draft.barcode.trim())
        return if (id == null) repository.create(clean) else repository.update(id, clean)
    }
}
