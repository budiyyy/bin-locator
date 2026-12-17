package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.ItemFilter
import id.binlocator.domain.model.Page
import id.binlocator.domain.repository.ItemRepository
import javax.inject.Inject

/** Daftar barang admin, berpaginasi (F6). */
class ListItemsUseCase @Inject constructor(
    private val repository: ItemRepository,
) {
    suspend operator fun invoke(
        filter: ItemFilter = ItemFilter(),
        page: Int = 1,
        perPage: Int = PER_PAGE,
    ): DomainResult<Page<Item>> =
        repository.list(filter.copy(query = filter.query.trim()), page.coerceAtLeast(1), perPage.coerceIn(1, 100))

    companion object {
        const val PER_PAGE = 50
    }
}
