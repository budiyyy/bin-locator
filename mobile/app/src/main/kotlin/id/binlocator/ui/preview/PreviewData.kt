package id.binlocator.ui.preview

import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.Location
import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.model.MapRack
import id.binlocator.domain.model.MapZone
import id.binlocator.domain.model.Rack
import id.binlocator.domain.model.RackRef
import id.binlocator.domain.model.Role
import id.binlocator.domain.model.User
import id.binlocator.domain.model.Zone
import id.binlocator.domain.model.ZoneRef

/** Data contoh untuk @Preview (tanpa jaringan). */
object PreviewData {
    val zoneA = Zone(1, "A", "Makanan Kering", GridArea(0, 0, 6, 5), rackCount = 3)
    val zoneB = Zone(2, "B", "Minuman", GridArea(6, 0, 4, 5), rackCount = 2)
    val zoneC = Zone(3, "C", "Kebutuhan Rumah", GridArea(0, 5, 10, 3), rackCount = 2)
    val zones = listOf(zoneA, zoneB, zoneC)

    val map = MapLayout(
        cols = 10,
        rows = 8,
        zones = listOf(
            MapZone(1, "A", zoneA.name, zoneA.area, listOf(MapRack(4, "02", 1, 1), MapRack(5, "03", 2, 1), MapRack(6, "04", 3, 1))),
            MapZone(2, "B", zoneB.name, zoneB.area, listOf(MapRack(7, "01", 7, 2), MapRack(8, "02", 8, 2))),
            MapZone(3, "C", zoneC.name, zoneC.area, listOf(MapRack(9, "01", 2, 6), MapRack(10, "02", 6, 6))),
        ),
    )

    val location = Location(ZoneRef(1, "A", "Makanan Kering"), RackRef(5, "03"), 2)

    val items = listOf(
        Item(12, "MKN-0012", "Mi Instan Goreng 85g", "8991234567890", location),
        Item(13, "MKN-0013", "Mi Instan Kuah Ayam Bawang 75g", "8991234567891", location.copy(level = 3)),
        Item(20, "MNM-0001", "Teh Botol 350ml", "8990000000001", Location(ZoneRef(2, "B", "Minuman"), RackRef(7, "01"), 1)),
    )

    val racks = listOf(
        Rack(5, zoneA.toRef(), "03", 2, 1, itemCount = 7),
        Rack(6, zoneA.toRef(), "04", 3, 1, itemCount = 0),
    )

    val admin = User(1, "admin", "Admin Gudang", Role.ADMIN)
    val users = listOf(
        admin,
        User(2, "picker01", "Siti", Role.PICKER),
        User(3, "picker02", "Budi", Role.PICKER, isActive = false),
    )
}
