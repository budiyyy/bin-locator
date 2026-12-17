package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.ItemDraft
import id.binlocator.domain.model.ItemFilter
import id.binlocator.domain.model.Page

interface ItemRepository {
    suspend fun search(query: String, limit: Int): DomainResult<List<Item>>
    suspend fun getById(id: Long): DomainResult<Item>
    suspend fun getByBarcode(barcode: String): DomainResult<Item>
    suspend fun list(filter: ItemFilter, page: Int, perPage: Int): DomainResult<Page<Item>>
    suspend fun create(draft: ItemDraft): DomainResult<Item>
    suspend fun update(id: Long, draft: ItemDraft): DomainResult<Item>
    suspend fun delete(id: Long): DomainResult<Unit>
}
