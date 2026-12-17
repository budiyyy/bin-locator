package id.binlocator.data.repository

import id.binlocator.data.testing.ApiTestRule
import id.binlocator.data.testing.Json
import id.binlocator.domain.error.DomainError
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Role
import id.binlocator.domain.model.UserUpdate
import id.binlocator.domain.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class UserRepositoryImplTest {

    @get:Rule
    val rule = ApiTestRule()

    private val repo by lazy { UserRepositoryImpl(rule.api) }

    @Test
    fun `daftar user dipetakan dan filter is_active dikirim`() = runTest {
        rule.enqueue(200, """{"data":[${Json.USER}]}""")
        assertEquals(DomainResult.Success(listOf(TestData.picker)), repo.list(isActive = true))
        assertEquals("/api/v1/users?is_active=true", rule.server.takeRequest().path)
    }

    @Test
    fun `update mengirim password null secara eksplisit`() = runTest {
        rule.enqueue(200, """{"data":${Json.USER}}""")
        repo.update(2, UserUpdate("Siti", Role.ADMIN, isActive = true, password = null))
        assertEquals(
            """{"name":"Siti","role":"admin","is_active":true,"password":null}""",
            rule.server.takeRequest().body.readUtf8(),
        )
    }

    @Test
    fun `LAST_ADMIN menjadi Conflict dengan pesan server`() = runTest {
        rule.enqueue(409, """{"error":{"code":"LAST_ADMIN","message":"Harus ada minimal satu admin aktif"}}""")
        val result = repo.update(1, UserUpdate("Admin", Role.PICKER, true, null))
        assertEquals(DomainResult.Failure(DomainError.Conflict("LAST_ADMIN", "Harus ada minimal satu admin aktif")), result)
    }
}
