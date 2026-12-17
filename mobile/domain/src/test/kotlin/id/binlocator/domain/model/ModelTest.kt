package id.binlocator.domain.model

import id.binlocator.domain.testing.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {

    @Test
    fun `kode lokasi mempertahankan nol di depan kode rak`() {
        assertEquals("A-03-2", TestData.location.code)
    }

    @Test
    fun `GridArea contains hanya sel di dalam area`() {
        val area = GridArea(2, 1, 3, 2) // x 2..4, y 1..2
        assertTrue(area.contains(2, 1))
        assertTrue(area.contains(4, 2))
        assertFalse(area.contains(5, 1))
        assertFalse(area.contains(2, 3))
    }

    @Test
    fun `GridArea overlaps mendeteksi tumpang tindih tapi bukan bersebelahan`() {
        val a = GridArea(0, 0, 6, 5)
        assertTrue(a.overlaps(GridArea(5, 4, 2, 2)))
        assertFalse(a.overlaps(GridArea(6, 0, 4, 5)))
        assertFalse(a.overlaps(GridArea(0, 5, 6, 1)))
    }

    @Test
    fun `Page hasMore benar saat masih ada halaman berikutnya`() {
        assertTrue(Page(List(50) { it }, page = 1, perPage = 50, total = 120).hasMore)
        assertFalse(Page(List(20) { it }, page = 3, perPage = 50, total = 120).hasMore)
    }

    @Test
    fun `findRackAt menemukan rak dan zonanya`() {
        val (zone, rack) = TestData.map.findRackAt(7, 2)!!
        assertEquals("B", zone.code)
        assertEquals("01", rack.code)
        assertNull(TestData.map.findRackAt(0, 0))
    }
}
