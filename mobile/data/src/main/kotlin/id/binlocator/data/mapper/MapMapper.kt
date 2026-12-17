package id.binlocator.data.mapper

import id.binlocator.data.remote.dto.MapDto
import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.model.MapRack
import id.binlocator.domain.model.MapZone

fun MapDto.toDomain(): MapLayout = MapLayout(
    cols = grid.cols,
    rows = grid.rows,
    zones = zones.map { z ->
        MapZone(
            id = z.id,
            code = z.code,
            name = z.name,
            area = GridArea(z.gridX, z.gridY, z.gridW, z.gridH),
            racks = z.racks.map { MapRack(it.id, it.code, it.gridX, it.gridY) },
        )
    },
)
