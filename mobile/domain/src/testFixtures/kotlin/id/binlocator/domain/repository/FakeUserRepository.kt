package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.NewUser
import id.binlocator.domain.model.User
import id.binlocator.domain.model.UserUpdate
import id.binlocator.domain.testing.TestData

class FakeUserRepository : UserRepository {
    var users: List<User> = listOf(TestData.admin, TestData.picker, TestData.inactivePicker)
    var listError: DomainResult.Failure? = null
    var saveResult: DomainResult<User> = DomainResult.Success(TestData.picker)

    val listCalls = mutableListOf<Boolean?>()
    val createCalls = mutableListOf<NewUser>()
    val updateCalls = mutableListOf<Pair<Long, UserUpdate>>()

    override suspend fun list(isActive: Boolean?): DomainResult<List<User>> {
        listCalls += isActive
        listError?.let { return it }
        return DomainResult.Success(users.filter { isActive == null || it.isActive == isActive })
    }

    override suspend fun create(user: NewUser): DomainResult<User> {
        createCalls += user
        return saveResult
    }

    override suspend fun update(id: Long, update: UserUpdate): DomainResult<User> {
        updateCalls += id to update
        return saveResult
    }
}
