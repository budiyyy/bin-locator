package id.binlocator.domain.error

import org.junit.Assert.assertEquals
import org.junit.Test

class DomainResultTest {

    @Test
    fun `map mengubah nilai sukses`() {
        val result: DomainResult<Int> = DomainResult.Success(2)
        assertEquals(DomainResult.Success(4), result.map { it * 2 })
    }

    @Test
    fun `map meneruskan kegagalan`() {
        val failure: DomainResult<Int> = DomainResult.Failure(DomainError.Network)
        assertEquals(failure, failure.map { it * 2 })
    }
}
