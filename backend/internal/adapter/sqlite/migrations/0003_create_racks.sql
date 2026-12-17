-- Tabel racks (rak) — docs/erd.md §2.4. Posisi di dalam area zona divalidasi di backend.
CREATE TABLE racks (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    zone_id    INTEGER NOT NULL REFERENCES zones (id) ON DELETE RESTRICT,
    code       TEXT    NOT NULL,
    grid_x     INTEGER NOT NULL,
    grid_y     INTEGER NOT NULL,
    created_at TEXT    NOT NULL,
    updated_at TEXT    NOT NULL,
    UNIQUE (zone_id, code),
    UNIQUE (grid_x, grid_y)
);
