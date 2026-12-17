package id.binlocator.data.repository

import id.binlocator.data.local.SessionDataStore
import id.binlocator.data.remote.AuthInterceptor
import id.binlocator.data.testing.ApiTestRule
import id.binlocator.data.testing.Json
import id.binlocator.data.testing.testDataStore
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.SessionSnapshot
import id.binlocator.domain.testing.TestData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant

class AuthRepositoryImplTest {

    @get:Rule(order = 0)
    val tmp = TemporaryFolder()

    private val store by lazy { SessionDataStore(testDataStore(tmp)) }

    @get:Rule(order = 1)
    val rule = ApiTestRule { listOf(AuthInterceptor(store)) }

    private val repo by lazy { AuthRepositoryImpl(rule.api) }

    @Test
    fun `login memetakan token, expires_at, dan user`() = runTest {
        rule.enqueue(200, """{"data":{"token":"abc","expires_at":"2026-12-23T08:30:00Z","user":${Json.USER}}}""")

        val session = (repo.login("picker01", "rahasia123") as DomainResult.Success).value

        assertEquals("abc", session.token)
        assertEquals(Instant.parse("2026-12-23T08:30:00Z"), session.expiresAt)
        assertEquals(TestData.picker, session.user)
        assertNull(rule.server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `login salah bukan sesi berakhir`() = runTest {
        rule.enqueue(401, """{"error":{"code":"INVALID_CREDENTIALS","message":"Username atau password salah"}}""")
        assertEquals(
            DomainResult.Failure(DomainError.Validation("Username atau password salah")),
            repo.login("picker01", "x"),
        )
    }

    @Test
    fun `token tersimpan dikirim sebagai Bearer`() = runTest {
        store.save(TestData.session())
        rule.enqueue(200, """{"data":${Json.USER}}""")

        repo.me()

        assertEquals("Bearer token-2", rule.server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `401 dari endpoint lain menghapus sesi dan menandai berakhir`() = runTest {
        store.save(TestData.session())
        rule.enqueue(401, """{"error":{"code":"UNAUTHENTICATED","message":"Sesi berakhir"}}""")

        assertEquals(DomainResult.Failure(DomainError.Unauthenticated), repo.me())
        assertEquals(SessionSnapshot(null, expired = true), store.observe().first())
    }

    @Test
    fun `logout 204 sukses`() = runTest {
        rule.enqueue(204)
        assertEquals(DomainResult.Success(Unit), repo.logout())
    }
}
