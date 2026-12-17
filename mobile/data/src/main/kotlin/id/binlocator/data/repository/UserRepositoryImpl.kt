package id.binlocator.data.repository

import id.binlocator.data.mapper.toDomain
import id.binlocator.data.mapper.toRequestDto
import id.binlocator.data.remote.BinLocatorApi
import id.binlocator.data.remote.safeApiCall
import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.NewUser
import id.binlocator.domain.model.User
import id.binlocator.domain.model.UserUpdate
import id.binlocator.domain.repository.UserRepository
import javax.inject.Inject

class UserRepositoryImpl @Inject constructor(
    private val api: BinLocatorApi,
) : UserRepository {

    override suspend fun list(isActive: Boolean?): DomainResult<List<User>> = safeApiCall {
        api.getUsers(isActive).data.map { it.toDomain() }
    }

    override suspend fun create(user: NewUser): DomainResult<User> = safeApiCall {
        api.createUser(user.toRequestDto()).data.toDomain()
    }

    override suspend fun update(id: Long, update: UserUpdate): DomainResult<User> = safeApiCall {
        api.updateUser(id, update.toRequestDto()).data.toDomain()
    }
}
