package id.binlocator.feature.admin.userform

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import id.binlocator.R
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.NewUser
import id.binlocator.domain.model.Role
import id.binlocator.domain.model.UserUpdate
import id.binlocator.domain.repository.FakeSessionRepository
import id.binlocator.domain.repository.FakeUserRepository
import id.binlocator.domain.testing.FixedClock
import id.binlocator.domain.testing.TestData
import id.binlocator.domain.usecase.GetUserUseCase
import id.binlocator.domain.usecase.ObserveSessionUseCase
import id.binlocator.domain.usecase.SaveUserUseCase
import id.binlocator.testing.MainDispatcherRule
import id.binlocator.ui.text.UiText
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric: `SavedStateHandle.toRoute()` butuh `android.os.Bundle` asli. */
@RunWith(RobolectricTestRunner::class)
class UserFormViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val users = FakeUserRepository()
    private val sessions = FakeSessionRepository(TestData.session(TestData.admin))

    private fun viewModel(userId: Long = UserFormDestination.NEW) = UserFormViewModel(
        SavedStateHandle(mapOf("userId" to userId)),
        GetUserUseCase(users),
        SaveUserUseCase(users),
        ObserveSessionUseCase(sessions, FixedClock()),
    )

    @Test
    fun `akun sendiri mengunci peran dan status aktif`() = runTest {
        val vm = viewModel(TestData.admin.id)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isSelf)

        vm.onAction(UserFormAction.RoleSelected(Role.PICKER))
        vm.onAction(UserFormAction.ActiveToggled(false))

        assertEquals(Role.ADMIN, vm.uiState.value.role)
        assertTrue(vm.uiState.value.isActive)
        assertFalse(vm.uiState.value.showDeactivateDialog)
    }

    @Test
    fun `menonaktifkan akun didahului konfirmasi`() = runTest {
        val vm = viewModel(TestData.picker.id)
        advanceUntilIdle()

        vm.onAction(UserFormAction.ActiveToggled(false))
        assertTrue(vm.uiState.value.showDeactivateDialog)
        assertTrue(vm.uiState.value.isActive)

        vm.onAction(UserFormAction.DeactivateConfirmed)
        assertFalse(vm.uiState.value.isActive)
        assertFalse(vm.uiState.value.showDeactivateDialog)
    }

    @Test
    fun `ubah tanpa password mengirim password null`() = runTest {
        val vm = viewModel(TestData.picker.id)
        advanceUntilIdle()
        vm.onAction(UserFormAction.NameChanged("Siti R."))

        vm.effects.test {
            vm.onAction(UserFormAction.SaveClicked)
            assertEquals(UserFormEffect.NavigateBackWithMessage(R.string.user_form_saved), awaitItem())
        }
        assertEquals(2L to UserUpdate("Siti R.", Role.PICKER, isActive = true, password = null), users.updateCalls.single())
    }

    @Test
    fun `tambah pengguna memvalidasi username dan password`() = runTest {
        val vm = viewModel()
        vm.onAction(UserFormAction.UsernameChanged("ab"))
        vm.onAction(UserFormAction.NameChanged("Ani"))
        vm.onAction(UserFormAction.PasswordChanged("123"))

        vm.onAction(UserFormAction.SaveClicked)

        val errors = vm.uiState.value.fieldErrors
        assertEquals(UiText.Res(R.string.error_username_format), errors[UserField.USERNAME])
        assertEquals(UiText.Res(R.string.error_password_length), errors[UserField.PASSWORD])
        assertTrue(users.createCalls.isEmpty())
    }

    @Test
    fun `tambah pengguna valid mengirim data`() = runTest {
        val vm = viewModel()
        vm.onAction(UserFormAction.UsernameChanged("Picker03"))
        vm.onAction(UserFormAction.NameChanged("Ani"))
        vm.onAction(UserFormAction.PasswordChanged("rahasia123"))
        vm.onAction(UserFormAction.RoleSelected(Role.ADMIN))

        vm.onAction(UserFormAction.SaveClicked)
        advanceUntilIdle()

        assertEquals(NewUser("picker03", "Ani", "rahasia123", Role.ADMIN), users.createCalls.single())
    }

    @Test
    fun `DUPLICATE ditampilkan di field Username`() = runTest {
        users.saveResult = DomainResult.Failure(DomainError.Conflict("DUPLICATE", "Username sudah dipakai"))
        val vm = viewModel()
        vm.onAction(UserFormAction.UsernameChanged("picker01"))
        vm.onAction(UserFormAction.NameChanged("Siti"))
        vm.onAction(UserFormAction.PasswordChanged("rahasia123"))

        vm.onAction(UserFormAction.SaveClicked)
        advanceUntilIdle()

        assertEquals(UiText.Dynamic("Username sudah dipakai"), vm.uiState.value.fieldErrors[UserField.USERNAME])
    }

    @Test
    fun `LAST_ADMIN ditampilkan lewat snackbar`() = runTest {
        users.saveResult = DomainResult.Failure(DomainError.Conflict("LAST_ADMIN", "Harus ada minimal satu admin aktif"))
        val vm = viewModel(TestData.picker.id)
        advanceUntilIdle()

        vm.effects.test {
            vm.onAction(UserFormAction.SaveClicked)
            assertEquals(UserFormEffect.ShowSnackbar(UiText.Dynamic("Harus ada minimal satu admin aktif")), awaitItem())
        }
    }
}
