package id.binlocator.data.mapper

import id.binlocator.data.remote.dto.SessionDto
import id.binlocator.domain.model.Session
import java.time.Instant

fun SessionDto.toDomain(): Session = Session(
    token = token,
    expiresAt = Instant.parse(expiresAt),
    user = user.toDomain(),
)

fun Session.toDto(): SessionDto = SessionDto(token = token, expiresAt = expiresAt.toString(), user = user.toDto())
