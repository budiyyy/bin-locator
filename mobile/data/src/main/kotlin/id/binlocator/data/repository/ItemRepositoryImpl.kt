package id.binlocator.data.repository

import id.binlocator.data.mapper.toDomain
import id.binlocator.data.mapper.toRequestDto
import id.binlocator.data.remote.BinLocatorApi
import id.binlocator.data.remote.safeApiCall
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.ItemDraft
import id.binlocator.domain.model.ItemFilter
import id.binlocator.domain.model.Page
import id.binlocator.domain.repository.ItemRepository
import javax.inject.Inject

class ItemRepositoryImpl @Inject constructor(
    private val api: BinLocatorApi,
) : ItemRepository {

    override suspend fun search(query: String, limit: Int): DomainResult<List<Item>> = safeApiCall {
        api.searchItems(query, limit).data.map { it.toDomain() }
    }

    override suspend fun getById(id: Long): DomainResult<Item> = safeApiCall { api.getItem(id).data.toDomain() }

    override suspend fun getByBarcode(barcode: String): DomainResult<Item> = safeApiCall {
        api.getItemByBarcode(barcode).data.toDomain()
    }

    override suspend fun list(filter: ItemFilter, page: Int, perPage: Int): DomainResult<Page<Item>> = safeApiCall {
        api.getItems(filter.query.ifBlank { null }, filter.zoneId, filter.rackId, page, perPage).toDomain()
    }

    override suspend fun create(draft: ItemDraft): DomainResult<Item> = safeApiCall {
        api.createItem(draft.toRequestDto()).data.toDomain()
    }

    override suspend fun update(id: Long, draft: ItemDraft): DomainResult<Item> = safeApiCall {
        api.updateItem(id, draft.toRequestDto()).data.toDomain()
    }

    override suspend fun delete(id: Long): DomainResult<Unit> = safeApiCall { api.deleteItem(id) }
}
