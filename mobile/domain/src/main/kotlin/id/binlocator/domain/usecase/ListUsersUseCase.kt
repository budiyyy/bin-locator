package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.User
import id.binlocator.domain.repository.UserRepository
import javax.inject.Inject

class ListUsersUseCase @Inject constructor(
    private val repository: UserRepository,
) {
    /** [isActive] null = semua. */
    suspend operator fun invoke(isActive: Boolean? = null): DomainResult<List<User>> = repository.list(isActive)
}
