package id.binlocator.domain.usecase

import app.cash.turbine.test
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.SessionState
import id.binlocator.domain.repository.FakeAuthRepository
import id.binlocator.domain.repository.FakeSessionRepository
import id.binlocator.domain.testing.FixedClock
import id.binlocator.domain.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthUseCasesTest {

    private val auth = FakeAuthRepository()
    private val sessions = FakeSessionRepository()
    private val clock = FixedClock()

    @Test
    fun `login sukses men-trim username dan menyimpan sesi`() = runTest {
        val result = LoginUseCase(auth, sessions)("  picker01 ", "rahasia123")

        assertEquals(DomainResult.Success(TestData.picker), result)
        assertEquals(listOf("picker01" to "rahasia123"), auth.loginCalls)
        assertEquals(TestData.session(), sessions.state.value.session)
    }

    @Test
    fun `login dengan input kosong tidak mengirim request`() = runTest {
        val result = LoginUseCase(auth, sessions)("  ", "")

        val error = (result as DomainResult.Failure).error as DomainError.Validation
        assertEquals(setOf("username", "password"), error.fields.keys)
        assertTrue(auth.loginCalls.isEmpty())
    }

    @Test
    fun `login gagal tidak menyimpan sesi`() = runTest {
        auth.loginResult = DomainResult.Failure(DomainError.Validation("Username atau password salah"))

        val result = LoginUseCase(auth, sessions)("picker01", "salah")

        assertEquals(DomainResult.Failure(DomainError.Validation("Username atau password salah")), result)
        assertNull(sessions.state.value.session)
    }

    @Test
    fun `logout menghapus sesi lokal walau server gagal`() = runTest {
        sessions.save(TestData.session())
        auth.logoutResult = DomainResult.Failure(DomainError.Network)

        LogoutUseCase(auth, sessions)()

        assertEquals(1, auth.logoutCalls)
        assertNull(sessions.state.value.session)
        assertEquals(false, sessions.state.value.expired)
    }

    @Test
    fun `observe session memetakan sesi aktif, kedaluwarsa, dan 401`() = runTest {
        val observe = ObserveSessionUseCase(sessions, clock)
        observe().test {
            assertEquals(SessionState.LoggedOut(expired = false), awaitItem())

            sessions.save(TestData.session())
            assertEquals(SessionState.LoggedIn(TestData.picker), awaitItem())

            sessions.clear(expired = true)
            assertEquals(SessionState.LoggedOut(expired = true), awaitItem())
        }
    }

    @Test
    fun `sesi yang expires_at-nya sudah lewat dianggap berakhir`() = runTest {
        sessions.save(TestData.session(expiresAt = TestData.NOW.minusSeconds(1)))
        ObserveSessionUseCase(sessions, clock)().test {
            assertEquals(SessionState.LoggedOut(expired = true), awaitItem())
        }
    }

    @Test
    fun `refresh session memperbarui user tersimpan`() = runTest {
        sessions.save(TestData.session())
        val renamed = TestData.picker.copy(name = "Siti R.")
        auth.meResult = DomainResult.Success(renamed)

        RefreshSessionUseCase(auth, sessions)()

        assertEquals(renamed, sessions.state.value.session?.user)
    }
}
