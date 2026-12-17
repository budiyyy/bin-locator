package id.binlocator.data.mapper

import id.binlocator.data.remote.dto.RackDto
import id.binlocator.data.remote.dto.RackRequestDto
import id.binlocator.domain.model.Rack
import id.binlocator.domain.model.RackDraft

fun RackDto.toDomain(): Rack = Rack(
    id = id,
    zone = zone.toDomain(),
    code = code,
    x = gridX,
    y = gridY,
    itemCount = itemCount,
)

fun RackDraft.toRequestDto(): RackRequestDto = RackRequestDto(zoneId = zoneId, code = code, gridX = x, gridY = y)
