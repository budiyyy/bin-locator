package id.binlocator.data.local

import id.binlocator.data.testing.testDataStore
import id.binlocator.domain.model.SessionSnapshot
import id.binlocator.domain.testing.TestData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SessionDataStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `sesi disimpan dan dibaca kembali utuh`() = runTest {
        val store = SessionDataStore(testDataStore(tmp))
        store.save(TestData.session(TestData.admin))

        assertEquals(SessionSnapshot(TestData.session(TestData.admin)), store.observe().first())
        assertEquals("token-1", store.currentToken())
    }

    @Test
    fun `update mengganti user tanpa mengubah token`() = runTest {
        val store = SessionDataStore(testDataStore(tmp))
        store.save(TestData.session())
        store.update { it.copy(user = it.user.copy(name = "Siti R.")) }

        val session = store.observe().first().session!!
        assertEquals("Siti R.", session.user.name)
        assertEquals("token-2", session.token)
    }

    @Test
    fun `clear biasa bukan berakhir, clear karena 401 berakhir`() = runTest {
        val store = SessionDataStore(testDataStore(tmp))
        store.save(TestData.session())

        store.clear()
        assertEquals(SessionSnapshot(null, expired = false), store.observe().first())
        assertNull(store.currentToken())

        store.save(TestData.session())
        store.clear(expired = true)
        assertEquals(SessionSnapshot(null, expired = true), store.observe().first())
    }
}
