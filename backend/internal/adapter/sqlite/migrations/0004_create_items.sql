-- Tabel items (barang) — docs/erd.md §2.5. Satu barang tepat satu lokasi (rack_id + level).
CREATE TABLE items (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    sku        TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    name       TEXT    NOT NULL,
    barcode    TEXT    NOT NULL UNIQUE,
    rack_id    INTEGER NOT NULL REFERENCES racks (id) ON DELETE RESTRICT,
    level      INTEGER NOT NULL CHECK (level >= 1),
    created_at TEXT    NOT NULL,
    updated_at TEXT    NOT NULL
);

CREATE INDEX idx_items_rack_id ON items (rack_id);
