package id.binlocator.data.repository

import id.binlocator.data.mapper.toDomain
import id.binlocator.data.remote.BinLocatorApi
import id.binlocator.data.remote.dto.LoginRequestDto
import id.binlocator.data.remote.safeApiCall
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.Session
import id.binlocator.domain.model.User
import id.binlocator.domain.repository.AuthRepository
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val api: BinLocatorApi,
) : AuthRepository {

    override suspend fun login(username: String, password: String): DomainResult<Session> = safeApiCall {
        api.login(LoginRequestDto(username, password)).data.toDomain()
    }

    override suspend fun logout(): DomainResult<Unit> = safeApiCall { api.logout() }

    override suspend fun me(): DomainResult<User> = safeApiCall { api.me().data.toDomain() }
}
