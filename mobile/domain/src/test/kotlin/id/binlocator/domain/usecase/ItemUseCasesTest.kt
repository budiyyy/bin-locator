package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.ItemDraft
import id.binlocator.domain.model.ItemFilter
import id.binlocator.domain.repository.FakeItemRepository
import id.binlocator.domain.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemUseCasesTest {

    private val repo = FakeItemRepository()

    @Test
    fun `search mengabaikan query kosong`() = runTest {
        val result = SearchItemsUseCase(repo)("   ")
        assertEquals(DomainResult.Success(emptyList<Any>()), result)
        assertTrue(repo.searchCalls.isEmpty())
    }

    @Test
    fun `search men-trim query dan membatasi limit`() = runTest {
        repo.searchResult = DomainResult.Success(listOf(TestData.mieGoreng))
        val result = SearchItemsUseCase(repo)("  mi goreng ", limit = 500)

        assertEquals(DomainResult.Success(listOf(TestData.mieGoreng)), result)
        assertEquals(listOf("mi goreng" to 50), repo.searchCalls)
    }

    @Test
    fun `search memotong query sampai 100 karakter`() = runTest {
        SearchItemsUseCase(repo)("x".repeat(150))
        assertEquals(100, repo.searchCalls.single().first.length)
    }

    @Test
    fun `barcode di-trim tapi huruf besar kecil dipertahankan`() = runTest {
        GetItemByBarcodeUseCase(repo)("  AbC123\n")
        assertEquals(listOf("AbC123"), repo.getByBarcodeCalls)
    }

    @Test
    fun `barcode kosong ditolak tanpa request`() = runTest {
        val result = GetItemByBarcodeUseCase(repo)("  ")
        assertTrue((result as DomainResult.Failure).error is DomainError.Validation)
        assertTrue(repo.getByBarcodeCalls.isEmpty())
    }

    @Test
    fun `list men-trim query dan menjaga halaman minimal 1`() = runTest {
        ListItemsUseCase(repo)(ItemFilter(query = " mi ", zoneId = 1), page = 0)
        assertEquals(Triple(ItemFilter("mi", 1, null), 1, 50), repo.listCalls.single())
    }

    @Test
    fun `save tanpa id membuat barang baru, dengan id mengubah`() = runTest {
        val draft = ItemDraft(" MKN-1 ", " Mi ", " 123 ", rackId = 5, level = 2)
        val useCase = SaveItemUseCase(repo)

        useCase(null, draft)
        useCase(12, draft)

        val clean = ItemDraft("MKN-1", "Mi", "123", 5, 2)
        assertEquals(listOf(clean), repo.createCalls)
        assertEquals(listOf(12L to clean), repo.updateCalls)
    }
}
