package id.binlocator.data.mapper

import id.binlocator.data.remote.dto.ZoneDto
import id.binlocator.data.remote.dto.ZoneRequestDto
import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.Zone
import id.binlocator.domain.model.ZoneDraft

fun ZoneDto.toDomain(): Zone = Zone(
    id = id,
    code = code,
    name = name,
    area = GridArea(gridX, gridY, gridW, gridH),
    rackCount = rackCount,
)

fun ZoneDraft.toRequestDto(): ZoneRequestDto = ZoneRequestDto(
    code = code,
    name = name,
    gridX = area.x,
    gridY = area.y,
    gridW = area.width,
    gridH = area.height,
)
