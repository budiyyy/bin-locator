package id.binlocator.feature.login

import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.repository.FakeAuthRepository
import id.binlocator.domain.repository.FakeSessionRepository
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.LoginUseCase
import id.binlocator.testing.MainDispatcherRule
import id.binlocator.ui.text.UiText
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val auth = FakeAuthRepository()
    private val sessions = FakeSessionRepository()
    private fun viewModel() = LoginViewModel(LoginUseCase(auth, sessions))

    private fun LoginViewModel.fill(username: String, password: String) {
        onAction(LoginAction.UsernameChanged(username))
        onAction(LoginAction.PasswordChanged(password))
    }

    @Test
    fun `field kosong menonaktifkan tombol dan tidak mengirim request`() = runTest {
        val vm = viewModel()
        vm.fill("picker01", "")
        assertFalse(vm.uiState.value.canSubmit)

        vm.onAction(LoginAction.SubmitClicked)
        advanceUntilIdle()

        assertTrue(auth.loginCalls.isEmpty())
    }

    @Test
    fun `login sukses menyimpan sesi dan tombol nonaktif selama request`() = runTest {
        val vm = viewModel()
        vm.fill("picker01", "rahasia123")

        vm.onAction(LoginAction.SubmitClicked)
        assertTrue(vm.uiState.value.isSubmitting)
        assertFalse(vm.uiState.value.canSubmit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isSubmitting)
        assertEquals(TestData.session(), sessions.state.value.session)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `INVALID_CREDENTIALS menampilkan pesan, mengosongkan password, username tetap`() = runTest {
        auth.loginResult = DomainResult.Failure(DomainError.Validation("Username atau password salah"))
        val vm = viewModel()
        vm.fill("picker01", "salah123")

        vm.onAction(LoginAction.SubmitClicked)
        advanceUntilIdle()

        with(vm.uiState.value) {
            assertEquals(UiText.Dynamic("Username atau password salah"), error)
            assertEquals("", password)
            assertEquals("picker01", username)
        }
    }

    @Test
    fun `ACCOUNT_INACTIVE menampilkan pesan server`() = runTest {
        auth.loginResult = DomainResult.Failure(DomainError.Forbidden("Akun Anda dinonaktifkan. Hubungi admin."))
        val vm = viewModel()
        vm.fill("picker02", "rahasia123")

        vm.onAction(LoginAction.SubmitClicked)
        advanceUntilIdle()

        assertEquals(UiText.Dynamic("Akun Anda dinonaktifkan. Hubungi admin."), vm.uiState.value.error)
    }

    @Test
    fun `gagal jaringan memakai pesan koneksi`() = runTest {
        auth.loginResult = DomainResult.Failure(DomainError.Network)
        val vm = viewModel()
        vm.fill("picker01", "rahasia123")

        vm.onAction(LoginAction.SubmitClicked)
        advanceUntilIdle()

        assertEquals(UiText.Res(R.string.error_network), vm.uiState.value.error)
    }

    @Test
    fun `mengetik menghapus error dan toggle password mengubah visibilitas`() = runTest {
        auth.loginResult = DomainResult.Failure(DomainError.Validation("Username atau password salah"))
        val vm = viewModel()
        vm.fill("picker01", "x")
        vm.onAction(LoginAction.SubmitClicked)
        advanceUntilIdle()

        vm.onAction(LoginAction.PasswordChanged("baru"))
        vm.onAction(LoginAction.PasswordVisibilityToggled)

        assertNull(vm.uiState.value.error)
        assertTrue(vm.uiState.value.isPasswordVisible)
    }
}
