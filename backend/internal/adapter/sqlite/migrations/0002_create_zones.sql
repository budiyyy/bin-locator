-- Tabel zones (zona) — docs/erd.md §2.3. Tumpang tindih area divalidasi di backend.
CREATE TABLE zones (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    code       TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    name       TEXT    NOT NULL,
    grid_x     INTEGER NOT NULL CHECK (grid_x >= 0),
    grid_y     INTEGER NOT NULL CHECK (grid_y >= 0),
    grid_w     INTEGER NOT NULL CHECK (grid_w >= 1),
    grid_h     INTEGER NOT NULL CHECK (grid_h >= 1),
    created_at TEXT    NOT NULL,
    updated_at TEXT    NOT NULL
);
