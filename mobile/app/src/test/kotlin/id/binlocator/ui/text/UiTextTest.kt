package id.binlocator.ui.text

import id.binlocator.R
import id.binlocator.domain.error.DomainError
import org.junit.Assert.assertEquals
import org.junit.Test

class UiTextTest {

    @Test
    fun `Network memakai string lokal`() {
        assertEquals(UiText.Res(R.string.error_network), DomainError.Network.toUiText())
    }

    @Test
    fun `pesan server dipakai apa adanya`() {
        assertEquals(
            UiText.Dynamic("Barang tidak ditemukan"),
            DomainError.NotFound("Barang tidak ditemukan").toUiText(),
        )
    }

    @Test
    fun `pesan kosong jatuh ke error_unknown`() {
        assertEquals(UiText.Res(R.string.error_unknown), DomainError.Server(null).toUiText())
        assertEquals(UiText.Res(R.string.error_unknown), DomainError.Forbidden("").toUiText())
    }
}
