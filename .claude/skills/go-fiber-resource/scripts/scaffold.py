#!/usr/bin/env python3
"""Generate kerangka file Go Fiber + Clean Architecture untuk backend Bin Locator.

Contoh:
    # sekali di awal: file dasar (domain/errors, usecase/ports, sqlite/db, httpapi/response, main, config, ...)
    python scaffold.py --init --module github.com/acme/bin-locator/backend

    # satu resource CRUD di semua lapisan
    python scaffold.py --entity Zone --label Zona
    python scaffold.py --entity Rack --label Rak --plural Racks

Aturan:
- Tidak pernah menimpa file yang sudah ada (dilaporkan sebagai SKIPPED).
- Module Go dibaca dari <root>/go.mod, atau --module.
- Setelah generate: isi semua 'TODO(skill)', lalu ikuti instruksi NEXT.
"""
from __future__ import annotations

import argparse
import re
import shutil
import subprocess
import sys
from pathlib import Path

TEMPLATES = Path(__file__).resolve().parent.parent / "templates"

# (template, path relatif dari <root>)
INIT_FILES = [
    ("init/go.mod.tmpl", "go.mod"),
    ("init/gitignore.tmpl", ".gitignore"),
    ("init/env.example.tmpl", ".env.example"),
    ("init/golangci.yml.tmpl", ".golangci.yml"),
    ("init/main.go.tmpl", "cmd/server/main.go"),
    ("init/main_test.go.tmpl", "cmd/server/main_test.go"),
    ("init/config.go.tmpl", "internal/config/config.go"),
    ("init/config_test.go.tmpl", "internal/config/config_test.go"),
    ("init/errors.go.tmpl", "internal/domain/errors.go"),
    ("init/errors_test.go.tmpl", "internal/domain/errors_test.go"),
    ("init/ports.go.tmpl", "internal/usecase/ports.go"),
    ("init/ports_test.go.tmpl", "internal/usecase/ports_test.go"),
    ("init/db.go.tmpl", "internal/adapter/sqlite/db.go"),
    ("init/db_test.go.tmpl", "internal/adapter/sqlite/db_test.go"),
    ("init/migrations_README.md.tmpl", "internal/adapter/sqlite/migrations/README.md"),
    ("init/response.go.tmpl", "internal/adapter/httpapi/response.go"),
    ("init/response_test.go.tmpl", "internal/adapter/httpapi/response_test.go"),
]

RESOURCE_FILES = [
    ("resource/entity.go.tmpl", "internal/domain/{file}.go"),
    ("resource/entity_test.go.tmpl", "internal/domain/{file}_test.go"),
    ("resource/service.go.tmpl", "internal/usecase/{file}.go"),
    ("resource/service_test.go.tmpl", "internal/usecase/{file}_test.go"),
    ("resource/repo.go.tmpl", "internal/adapter/sqlite/{file}_repo.go"),
    ("resource/repo_test.go.tmpl", "internal/adapter/sqlite/{file}_repo_test.go"),
    ("resource/handler.go.tmpl", "internal/adapter/httpapi/{file}_handler.go"),
    ("resource/handler_test.go.tmpl", "internal/adapter/httpapi/{file}_handler_test.go"),
    # migrasi ditangani terpisah (butuh nomor urut)
]

MIGRATIONS_DIR = "internal/adapter/sqlite/migrations"
PASCAL = re.compile(r"^[A-Z][A-Za-z0-9]*$")
MODULE_RE = re.compile(r"^[\w.\-~]+(/[\w.\-~]+)*$")


def snake(name: str) -> str:
    return re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "_", name).lower()


def lower_camel(name: str) -> str:
    return name[0].lower() + name[1:]


def pluralize(name: str) -> str:
    if re.search(r"[^aeiou]y$", name):
        return name[:-1] + "ies"
    if re.search(r"(s|x|z|ch|sh)$", name):
        return name + "es"
    return name + "s"


def detect_module(root: Path) -> str | None:
    gomod = root / "go.mod"
    if gomod.exists():
        m = re.search(r"^module\s+(\S+)", gomod.read_text(encoding="utf-8"), re.M)
        if m:
            return m.group(1)
    return None


def render(tmpl: str, vals: dict[str, str]) -> str:
    text = (TEMPLATES / tmpl).read_text(encoding="utf-8")
    for k, v in vals.items():
        text = text.replace("{{" + k + "}}", v)
    leftover = re.findall(r"\{\{\w+\}\}", text)
    if leftover:
        raise SystemExit(f"ERROR: placeholder tidak terisi di {tmpl}: {sorted(set(leftover))}")
    return text


def write(target: Path, text: str, dry_run: bool, created: list[Path]) -> None:
    if target.exists():
        print(f"SKIPPED  {target}  (sudah ada, ubah secara manual)")
        return
    if dry_run:
        print(f"DRY-RUN  {target}")
        return
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(text, encoding="utf-8", newline="\n")
    created.append(target)
    print(f"CREATED  {target}")


def next_migration(root: Path, table: str) -> tuple[Path | None, str]:
    mdir = root / MIGRATIONS_DIR
    existing = sorted(mdir.glob("*.sql")) if mdir.is_dir() else []
    for f in existing:
        if f.name.endswith(f"_create_{table}.sql"):
            return None, f.name
    numbers = [int(m.group(1)) for f in existing if (m := re.match(r"^(\d+)_", f.name))]
    name = f"{(max(numbers) if numbers else 0) + 1:04d}_create_{table}.sql"
    return mdir / name, name


def gofmt(files: list[Path]) -> None:
    go_files = [str(f) for f in files if f.suffix == ".go"]
    if go_files and shutil.which("gofmt"):
        subprocess.run(["gofmt", "-w", *go_files], check=False)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--init", action="store_true", help="buat file dasar backend (sekali)")
    ap.add_argument("--entity", help="PascalCase tunggal, mis. Zone")
    ap.add_argument("--label", help="nama Bahasa Indonesia untuk pesan, mis. Zona")
    ap.add_argument("--plural", help="PascalCase jamak bila tidak beraturan (default: aturan bahasa Inggris)")
    ap.add_argument("--root", default="backend", help="folder backend Go (berisi go.mod)")
    ap.add_argument("--module", help="module path Go; wajib untuk --init bila go.mod belum ada")
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args()

    if not a.init and not a.entity:
        ap.error("butuh --init dan/atau --entity")
    if a.entity and not a.label:
        ap.error("--entity butuh --label (nama Bahasa Indonesia, mis. --label Zona)")

    root = Path(a.root)
    module = a.module or detect_module(root)
    if not module:
        print(f"ERROR: {root / 'go.mod'} tidak ditemukan. Jalankan dengan --init --module <module/path>.")
        return 2
    if not MODULE_RE.match(module):
        print(f"ERROR: --module tidak valid: {module!r}")
        return 2

    created: list[Path] = []
    vals: dict[str, str] = {"MODULE": module}

    if a.init:
        print(f"[init] root={root} module={module}")
        for tmpl, rel in INIT_FILES:
            write(root / rel, render(tmpl, vals), a.dry_run, created)

    if a.entity:
        plural = a.plural or pluralize(a.entity)
        for label, value in (("entity", a.entity), ("plural", plural)):
            if not PASCAL.match(value):
                print(f"ERROR: --{label} harus PascalCase, dapat: {value!r}")
                return 2
        if not (root / "internal/domain/errors.go").exists() and not a.init:
            print("ERROR: file dasar belum ada. Jalankan dulu: scaffold.py --init")
            return 2

        table = snake(plural)
        vals.update(
            ENTITY=a.entity,
            entity=lower_camel(a.entity),
            TABLE=table,
            ROUTE=table.replace("_", "-"),
            LABEL=a.label,
            LABEL_LOWER=a.label.lower(),
        )
        file = snake(a.entity)
        print(f"[resource] entity={a.entity} table={table} route=/{vals['ROUTE']} label={a.label}")
        for tmpl, rel in RESOURCE_FILES:
            write(root / rel.format(file=file), render(tmpl, vals), a.dry_run, created)

        mig_path, mig_name = next_migration(root, table)
        if mig_path is None:
            print(f"SKIPPED  migrasi {mig_name}  (sudah ada)")
        else:
            write(mig_path, render("resource/migration.sql.tmpl", vals), a.dry_run, created)

    if not a.dry_run:
        gofmt(created)

    print("\nNEXT:")
    step = 1
    if a.init:
        print(f"  {step}. cd {root} && go mod tidy")
        step += 1
    if a.entity:
        e = a.entity
        print(f"  {step}. Isi semua 'TODO(skill)' (grep -rn 'TODO(skill)' {root}) - samakan dengan docs/erd.md & docs/api-contract.md.")
        step += 1
        print(f"  {step}. Wiring di {root}/cmd/server/main.go (di bawah 'scaffold:wire'), tambahkan import usecase:")
        print(f"       {lower_camel(e)}Svc := usecase.New{e}Service(sqlite.New{e}Repo(db), usecase.SystemClock{{}})")
        print(f"       httpapi.New{e}Handler({lower_camel(e)}Svc).Register(admin)   // atau grup login bila endpoint picker")
        step += 1
    print(f"  {step}. cd {root} && go test ./...  (lalu golangci-lint run bila terpasang)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
