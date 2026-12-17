package id.binlocator.domain.repository

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Session
import id.binlocator.domain.model.User
import id.binlocator.domain.testing.TestData

class FakeAuthRepository : AuthRepository {
    var loginResult: DomainResult<Session> = DomainResult.Success(TestData.session())
    var logoutResult: DomainResult<Unit> = DomainResult.Success(Unit)
    var meResult: DomainResult<User> = DomainResult.Success(TestData.picker)

    val loginCalls = mutableListOf<Pair<String, String>>()
    var logoutCalls = 0
        private set
    var meCalls = 0
        private set

    override suspend fun login(username: String, password: String): DomainResult<Session> {
        loginCalls += username to password
        return loginResult
    }

    override suspend fun logout(): DomainResult<Unit> {
        logoutCalls++
        return logoutResult
    }

    override suspend fun me(): DomainResult<User> {
        meCalls++
        return meResult
    }
}
