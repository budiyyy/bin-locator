package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Item
import id.binlocator.domain.repository.ItemRepository
import javax.inject.Inject

/** Pencarian fuzzy (F2). Query di-trim; query kosong tidak mengirim request. */
class SearchItemsUseCase @Inject constructor(
    private val repository: ItemRepository,
) {
    suspend operator fun invoke(query: String, limit: Int = DEFAULT_LIMIT): DomainResult<List<Item>> {
        val q = query.trim().take(MAX_QUERY_LENGTH)
        if (q.isEmpty()) return DomainResult.Success(emptyList())
        return repository.search(q, limit.coerceIn(1, MAX_LIMIT))
    }

    companion object {
        const val DEFAULT_LIMIT = 20
        const val MAX_LIMIT = 50
        const val MAX_QUERY_LENGTH = 100
    }
}
