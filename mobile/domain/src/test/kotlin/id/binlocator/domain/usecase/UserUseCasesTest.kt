package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.NewUser
import id.binlocator.domain.model.Role
import id.binlocator.domain.model.UserUpdate
import id.binlocator.domain.repository.FakeUserRepository
import id.binlocator.domain.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserUseCasesTest {

    private val repo = FakeUserRepository()

    @Test
    fun `tambah user men-trim dan mengecilkan username`() = runTest {
        SaveUserUseCase(repo)(NewUser(" Picker03 ", " Ani ", "rahasia123", Role.PICKER))
        assertEquals(NewUser("picker03", "Ani", "rahasia123", Role.PICKER), repo.createCalls.single())
    }

    @Test
    fun `ubah user dengan password kosong berarti tidak diganti`() = runTest {
        SaveUserUseCase(repo)(2, UserUpdate(" Siti ", Role.PICKER, isActive = false, password = ""))
        val (id, update) = repo.updateCalls.single()
        assertEquals(2L, id)
        assertEquals("Siti", update.name)
        assertNull(update.password)
    }

    @Test
    fun `GetUser mencari dari daftar`() = runTest {
        assertEquals(DomainResult.Success(TestData.picker), GetUserUseCase(repo)(2))
        assertEquals(DomainResult.Failure(DomainError.NotFound("Pengguna tidak ditemukan")), GetUserUseCase(repo)(9))
    }

    @Test
    fun `ListUsers meneruskan filter status`() = runTest {
        val result = ListUsersUseCase(repo)(isActive = false) as DomainResult.Success
        assertEquals(listOf(TestData.inactivePicker), result.value)
        assertEquals(listOf<Boolean?>(false), repo.listCalls)
    }
}
