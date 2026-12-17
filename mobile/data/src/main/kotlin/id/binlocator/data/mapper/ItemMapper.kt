package id.binlocator.data.mapper

import id.binlocator.data.remote.dto.ItemDto
import id.binlocator.data.remote.dto.ItemRequestDto
import id.binlocator.data.remote.dto.LocationDto
import id.binlocator.data.remote.dto.PagedResponse
import id.binlocator.data.remote.dto.RackRefDto
import id.binlocator.data.remote.dto.ZoneRefDto
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.ItemDraft
import id.binlocator.domain.model.Location
import id.binlocator.domain.model.Page
import id.binlocator.domain.model.RackRef
import id.binlocator.domain.model.ZoneRef

fun ZoneRefDto.toDomain(): ZoneRef = ZoneRef(id = id, code = code, name = name)

fun RackRefDto.toDomain(): RackRef = RackRef(id = id, code = code)

fun LocationDto.toDomain(): Location = Location(zone = zone.toDomain(), rack = rack.toDomain(), level = level)

fun ItemDto.toDomain(): Item = Item(
    id = id,
    sku = sku,
    name = name,
    barcode = barcode,
    location = location.toDomain(),
)

fun ItemDraft.toRequestDto(): ItemRequestDto = ItemRequestDto(
    sku = sku,
    name = name,
    barcode = barcode,
    rackId = rackId,
    level = level,
)

fun PagedResponse<ItemDto>.toDomain(): Page<Item> = Page(
    items = data.map { it.toDomain() },
    page = meta.page,
    perPage = meta.perPage,
    total = meta.total,
)
