package id.binlocator.data.mapper

import id.binlocator.data.remote.dto.UserCreateRequestDto
import id.binlocator.data.remote.dto.UserDto
import id.binlocator.data.remote.dto.UserUpdateRequestDto
import id.binlocator.domain.model.NewUser
import id.binlocator.domain.model.Role
import id.binlocator.domain.model.User
import id.binlocator.domain.model.UserUpdate

fun String.toRole(): Role = if (equals("admin", ignoreCase = true)) Role.ADMIN else Role.PICKER

fun Role.toApi(): String = when (this) {
    Role.ADMIN -> "admin"
    Role.PICKER -> "picker"
}

fun UserDto.toDomain(): User = User(
    id = id,
    username = username,
    name = name,
    role = role.toRole(),
    isActive = isActive,
)

fun User.toDto(): UserDto = UserDto(id, username, name, role.toApi(), isActive)

fun NewUser.toRequestDto(): UserCreateRequestDto =
    UserCreateRequestDto(username = username, name = name, password = password, role = role.toApi())

fun UserUpdate.toRequestDto(): UserUpdateRequestDto =
    UserUpdateRequestDto(name = name, role = role.toApi(), isActive = isActive, password = password)
