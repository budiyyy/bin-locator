package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.MapLayout

/** Denah gudang; implementasi menyimpan hasil di memori (tech.md §4.6). */
interface MapRepository {
    suspend fun getMap(): DomainResult<MapLayout>

    /** Membuang cache; dipanggil setelah zona/rak disimpan atau dihapus. */
    fun invalidate()
}
