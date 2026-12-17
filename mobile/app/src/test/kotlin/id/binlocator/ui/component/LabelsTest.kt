package id.binlocator.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class LabelsTest {

    @Test
    fun `inisial dua kata pertama dalam huruf besar`() {
        assertEquals("SR", initialsOf("siti rahma dewi"))
        assertEquals("AG", initialsOf("  Admin   Gudang "))
    }

    @Test
    fun `satu kata memakai huruf pertama, kosong menjadi tanda tanya`() {
        assertEquals("A", initialsOf("admin"))
        assertEquals("?", initialsOf("   "))
    }
}
