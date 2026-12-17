package domain

import "sort"

// MapLayout adalah seluruh denah gudang (GET /map).
type MapLayout struct {
	Cols  int
	Rows  int
	Zones []MapZone
}

// MapZone adalah satu zona di denah beserta raknya.
type MapZone struct {
	ID    int64
	Code  string
	Name  string
	Area  GridArea
	Racks []MapRack
}

// MapRack adalah satu rak di denah.
type MapRack struct {
	ID   int64
	Code string
	X, Y int
}

// BuildMap menyusun denah: zona urut kode, rak urut kode; cols/rows = maks x+w / y+h, 0 bila kosong (AC-F5-01).
func BuildMap(zones []Zone, racks []Rack) MapLayout {
	byZone := map[int64][]MapRack{}
	for _, r := range racks {
		byZone[r.Zone.ID] = append(byZone[r.Zone.ID], MapRack{ID: r.ID, Code: r.Code, X: r.X, Y: r.Y})
	}
	out := MapLayout{Zones: make([]MapZone, 0, len(zones))}
	for _, z := range zones {
		rs := byZone[z.ID]
		if rs == nil {
			rs = []MapRack{}
		}
		sort.Slice(rs, func(i, j int) bool { return rs[i].Code < rs[j].Code })
		out.Zones = append(out.Zones, MapZone{ID: z.ID, Code: z.Code, Name: z.Name, Area: z.Area, Racks: rs})
		out.Cols = max(out.Cols, z.Area.X+z.Area.W)
		out.Rows = max(out.Rows, z.Area.Y+z.Area.H)
	}
	sort.Slice(out.Zones, func(i, j int) bool { return out.Zones[i].Code < out.Zones[j].Code })
	return out
}
