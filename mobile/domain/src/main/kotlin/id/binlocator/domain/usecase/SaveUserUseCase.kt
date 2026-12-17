package id.binlocator.domain.usecase

import id.binlocator.domain.error.DomainResult
import id.binlocator.domain.model.NewUser
import id.binlocator.domain.model.User
import id.binlocator.domain.model.UserUpdate
import id.binlocator.domain.repository.UserRepository
import javax.inject.Inject

/** Tambah atau ubah pengguna. Username disimpan huruf kecil; password kosong saat ubah = tidak diganti. */
class SaveUserUseCase @Inject constructor(
    private val repository: UserRepository,
) {
    suspend operator fun invoke(user: NewUser): DomainResult<User> =
        repository.create(user.copy(username = user.username.trim().lowercase(), name = user.name.trim()))

    suspend operator fun invoke(id: Long, update: UserUpdate): DomainResult<User> =
        repository.update(
            id,
            update.copy(name = update.name.trim(), password = update.password?.takeIf { it.isNotEmpty() }),
        )
}
