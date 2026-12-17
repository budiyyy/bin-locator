package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.ItemDraft
import id.binlocator.domain.model.ItemFilter
import id.binlocator.domain.model.Page
import id.binlocator.domain.testing.TestData

/** Fake untuk test :domain dan :app (testFixtures). Atur hasil lewat properti, cek panggilan. */
class FakeItemRepository : ItemRepository {
    var searchResult: DomainResult<List<Item>> = DomainResult.Success(emptyList())
    var getByIdResult: DomainResult<Item> = DomainResult.Success(TestData.mieGoreng)
    var getByBarcodeResult: DomainResult<Item> = DomainResult.Success(TestData.mieGoreng)
    var listResult: (ItemFilter, Int, Int) -> DomainResult<Page<Item>> =
        { _, page, perPage -> DomainResult.Success(Page(emptyList(), page, perPage, 0)) }
    var saveResult: DomainResult<Item> = DomainResult.Success(TestData.mieGoreng)
    var deleteResult: DomainResult<Unit> = DomainResult.Success(Unit)

    val searchCalls = mutableListOf<Pair<String, Int>>()
    val getByIdCalls = mutableListOf<Long>()
    val getByBarcodeCalls = mutableListOf<String>()
    val listCalls = mutableListOf<Triple<ItemFilter, Int, Int>>()
    val createCalls = mutableListOf<ItemDraft>()
    val updateCalls = mutableListOf<Pair<Long, ItemDraft>>()
    val deleteCalls = mutableListOf<Long>()

    override suspend fun search(query: String, limit: Int): DomainResult<List<Item>> {
        searchCalls += query to limit
        return searchResult
    }

    override suspend fun getById(id: Long): DomainResult<Item> {
        getByIdCalls += id
        return getByIdResult
    }

    override suspend fun getByBarcode(barcode: String): DomainResult<Item> {
        getByBarcodeCalls += barcode
        return getByBarcodeResult
    }

    override suspend fun list(filter: ItemFilter, page: Int, perPage: Int): DomainResult<Page<Item>> {
        listCalls += Triple(filter, page, perPage)
        return listResult(filter, page, perPage)
    }

    override suspend fun create(draft: ItemDraft): DomainResult<Item> {
        createCalls += draft
        return saveResult
    }

    override suspend fun update(id: Long, draft: ItemDraft): DomainResult<Item> {
        updateCalls += id to draft
        return saveResult
    }

    override suspend fun delete(id: Long): DomainResult<Unit> {
        deleteCalls += id
        return deleteResult
    }
}
