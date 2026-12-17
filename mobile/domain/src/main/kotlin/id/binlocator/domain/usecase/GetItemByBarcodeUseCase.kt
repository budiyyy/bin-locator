package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Item
import id.binlocator.domain.repository.ItemRepository
import javax.inject.Inject

/** Mencari barang dari hasil scan (F3). Spasi di awal/akhir di-trim; huruf besar/kecil dipertahankan. */
class GetItemByBarcodeUseCase @Inject constructor(
    private val repository: ItemRepository,
) {
    suspend operator fun invoke(barcode: String): DomainResult<Item> {
        val value = barcode.trim()
        if (value.isEmpty()) {
            return DomainResult.Failure(DomainError.Validation("Barcode kosong", mapOf("barcode" to "Barcode wajib diisi")))
        }
        return repository.getByBarcode(value)
    }
}
