package id.binlocator.domain.testing

import id.binlocator.domain.model.Clock
import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.Item
import id.binlocator.domain.model.Location
import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.model.MapRack
import id.binlocator.domain.model.MapZone
import id.binlocator.domain.model.Rack
import id.binlocator.domain.model.RackRef
import id.binlocator.domain.model.Role
import id.binlocator.domain.model.Session
import id.binlocator.domain.model.User
import id.binlocator.domain.model.Zone
import id.binlocator.domain.model.ZoneRef
import java.time.Instant

/** Data contoh bersama untuk test :domain, :data, dan :app. */
object TestData {
    val NOW: Instant = Instant.parse("2026-12-16T08:30:00Z")

    val zoneA = Zone(1, "A", "Makanan Kering", GridArea(0, 0, 6, 5), rackCount = 2)
    val zoneB = Zone(2, "B", "Minuman", GridArea(6, 0, 4, 5), rackCount = 1)

    val rackA03 = Rack(5, zoneA.toRef(), "03", x = 2, y = 1, itemCount = 2)
    val rackA04 = Rack(6, zoneA.toRef(), "04", x = 3, y = 1, itemCount = 0)
    val rackB01 = Rack(7, zoneB.toRef(), "01", x = 7, y = 2, itemCount = 1)

    val location = Location(ZoneRef(1, "A", "Makanan Kering"), RackRef(5, "03"), level = 2)

    val mieGoreng = Item(12, "MKN-0012", "Mi Instan Goreng 85g", "8991234567890", location)
    val mieKuah = Item(13, "MKN-0013", "Mi Instan Kuah 75g", "8991234567891", location.copy(level = 3))
    val tehBotol = Item(
        20, "MNM-0001", "Teh Botol 350ml", "8990000000001",
        Location(ZoneRef(2, "B", "Minuman"), RackRef(7, "01"), level = 1),
    )

    val map = MapLayout(
        cols = 10,
        rows = 5,
        zones = listOf(
            MapZone(1, "A", "Makanan Kering", zoneA.area, listOf(MapRack(5, "03", 2, 1), MapRack(6, "04", 3, 1))),
            MapZone(2, "B", "Minuman", zoneB.area, listOf(MapRack(7, "01", 7, 2))),
        ),
    )

    val admin = User(1, "admin", "Admin Gudang", Role.ADMIN)
    val picker = User(2, "picker01", "Siti", Role.PICKER)
    val inactivePicker = User(3, "picker02", "Budi", Role.PICKER, isActive = false)

    fun session(user: User = picker, expiresAt: Instant = NOW.plusSeconds(7 * 24 * 3600)) =
        Session(token = "token-${user.id}", expiresAt = expiresAt, user = user)
}

/** Jam tetap untuk test. */
class FixedClock(var instant: Instant = TestData.NOW) : Clock {
    override fun now(): Instant = instant
}
