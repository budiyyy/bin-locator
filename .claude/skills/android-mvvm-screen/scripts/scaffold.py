#!/usr/bin/env python3
"""Generate kerangka layar Android (Compose + M3 + MVVM + Clean Architecture) untuk Bin Locator.

Contoh:
    # sekali di awal: DomainError/DomainResult, ErrorMapper, BinLocatorApi, UiText, komponen state, test rule
    python scaffold.py --init

    # satu layar daftar beserta domain & data pendukungnya
    python scaffold.py --screen ItemList --feature admin/items --entity Item --usecase GetItems

Aturan:
- Tidak pernah menimpa file yang sudah ada (dilaporkan sebagai SKIPPED).
- Package dibaca dari namespace di <root>/app/build.gradle(.kts), atau --package.
- Struktur & penamaan mengikuti reference/conventions.md. Setelah generate: isi semua 'TODO(skill)'.
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

TEMPLATES = Path(__file__).resolve().parent.parent / "templates"

# (template, path relatif dari <root>); {pkg} = package sebagai path
INIT_FILES = [
    ("init/DomainError.kt.tmpl", "domain/src/main/kotlin/{pkg}/domain/error/DomainError.kt"),
    ("init/DomainResult.kt.tmpl", "domain/src/main/kotlin/{pkg}/domain/error/DomainResult.kt"),
    ("init/DomainResultTest.kt.tmpl", "domain/src/test/kotlin/{pkg}/domain/error/DomainResultTest.kt"),
    ("init/ErrorMapper.kt.tmpl", "data/src/main/kotlin/{pkg}/data/remote/ErrorMapper.kt"),
    ("init/ErrorMapperTest.kt.tmpl", "data/src/test/kotlin/{pkg}/data/remote/ErrorMapperTest.kt"),
    ("init/BinLocatorApi.kt.tmpl", "data/src/main/kotlin/{pkg}/data/remote/BinLocatorApi.kt"),
    ("init/UiText.kt.tmpl", "app/src/main/kotlin/{pkg}/ui/text/UiText.kt"),
    ("init/UiTextTest.kt.tmpl", "app/src/test/kotlin/{pkg}/ui/text/UiTextTest.kt"),
    ("init/Spacing.kt.tmpl", "app/src/main/kotlin/{pkg}/ui/theme/Spacing.kt"),
    ("init/StateComponents.kt.tmpl", "app/src/main/kotlin/{pkg}/ui/component/StateComponents.kt"),
    ("init/StateComponentsTest.kt.tmpl", "app/src/androidTest/kotlin/{pkg}/ui/component/StateComponentsTest.kt"),
    ("init/MainDispatcherRule.kt.tmpl", "app/src/test/kotlin/{pkg}/testing/MainDispatcherRule.kt"),
]

SCREEN_FILES = [
    # :domain
    ("screen/Model.kt.tmpl", "domain/src/main/kotlin/{pkg}/domain/model/{ENTITY}.kt"),
    ("screen/Repository.kt.tmpl", "domain/src/main/kotlin/{pkg}/domain/repository/{ENTITY}Repository.kt"),
    ("screen/UseCase.kt.tmpl", "domain/src/main/kotlin/{pkg}/domain/usecase/{USECASE}UseCase.kt"),
    ("screen/FakeRepository.kt.tmpl", "domain/src/testFixtures/kotlin/{pkg}/domain/repository/Fake{ENTITY}Repository.kt"),
    # :data
    ("screen/Dto.kt.tmpl", "data/src/main/kotlin/{pkg}/data/remote/dto/{ENTITY}Dto.kt"),
    ("screen/Mapper.kt.tmpl", "data/src/main/kotlin/{pkg}/data/mapper/{ENTITY}Mapper.kt"),
    ("screen/RepositoryImpl.kt.tmpl", "data/src/main/kotlin/{pkg}/data/repository/{ENTITY}RepositoryImpl.kt"),
    # :app feature
    ("screen/Contract.kt.tmpl", "app/src/main/kotlin/{pkg}/feature/{feature}/{SCREEN}Contract.kt"),
    ("screen/ViewModel.kt.tmpl", "app/src/main/kotlin/{pkg}/feature/{feature}/{SCREEN}ViewModel.kt"),
    ("screen/Route.kt.tmpl", "app/src/main/kotlin/{pkg}/feature/{feature}/{SCREEN}Route.kt"),
    ("screen/Screen.kt.tmpl", "app/src/main/kotlin/{pkg}/feature/{feature}/{SCREEN}Screen.kt"),
    ("screen/Destination.kt.tmpl", "app/src/main/kotlin/{pkg}/feature/{feature}/{SCREEN}Destination.kt"),
    ("screen/ViewModelTest.kt.tmpl", "app/src/test/kotlin/{pkg}/feature/{feature}/{SCREEN}ViewModelTest.kt"),
    ("screen/ScreenTest.kt.tmpl", "app/src/androidTest/kotlin/{pkg}/feature/{feature}/{SCREEN}ScreenTest.kt"),
]

PASCAL = re.compile(r"^[A-Z][A-Za-z0-9]*$")
FEATURE = re.compile(r"^[a-z][a-z0-9]*(/[a-z][a-z0-9]*)*$")
PACKAGE = re.compile(r"^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$")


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


def detect_package(app_dir: Path) -> str | None:
    for name in ("build.gradle.kts", "build.gradle"):
        f = app_dir / name
        if f.exists():
            m = re.search(r'namespace\s*=?\s*["\']([\w.]+)["\']', f.read_text(encoding="utf-8"))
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


def write(target: Path, text: str, dry_run: bool) -> None:
    if target.exists():
        print(f"SKIPPED  {target}  (sudah ada, tambahkan secara manual)")
        return
    if dry_run:
        print(f"DRY-RUN  {target}")
        return
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(text, encoding="utf-8", newline="\n")
    print(f"CREATED  {target}")


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--init", action="store_true", help="buat file dasar bersama (sekali)")
    ap.add_argument("--screen", help="PascalCase, mis. ItemList")
    ap.add_argument("--feature", help="paket fitur, huruf kecil dipisah '/', mis. admin/items")
    ap.add_argument("--entity", help="PascalCase, mis. Item")
    ap.add_argument("--usecase", help="PascalCase tanpa akhiran UseCase, mis. GetItems")
    ap.add_argument("--plural", help="PascalCase jamak entity bila tidak beraturan (dipakai nama method API)")
    ap.add_argument("--root", default="mobile", help="folder project Android (berisi app/, data/, domain/)")
    ap.add_argument("--package", help="override package, mis. id.binlocator")
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args()

    screen_args = (a.screen, a.feature, a.entity, a.usecase)
    if not a.init and not any(screen_args):
        ap.error("butuh --init dan/atau --screen --feature --entity --usecase")
    if any(screen_args) and not all(screen_args):
        ap.error("--screen, --feature, --entity, dan --usecase harus diisi bersama")

    root = Path(a.root)
    app_dir = root / "app"
    if not app_dir.is_dir():
        print(f"ERROR: folder {app_dir} tidak ditemukan. Buat project Android 3 modul dulu (docs/tech.md §4.2).")
        return 2

    pkg = a.package or detect_package(app_dir)
    if not pkg or not PACKAGE.match(pkg):
        print("ERROR: package tidak terdeteksi dari app/build.gradle.kts (namespace). Isi --package.")
        return 2

    vals: dict[str, str] = {"PACKAGE": pkg}
    path_vals: dict[str, str] = {"pkg": pkg.replace(".", "/")}

    if a.init:
        print(f"[init] root={root} package={pkg}")
        for tmpl, rel in INIT_FILES:
            write(root / rel.format(**path_vals), render(tmpl, vals), a.dry_run)

    if a.screen:
        usecase = a.usecase.removesuffix("UseCase")
        plural = a.plural or pluralize(a.entity)
        for label, value in (("screen", a.screen), ("entity", a.entity), ("usecase", usecase), ("plural", plural)):
            if not PASCAL.match(value):
                print(f"ERROR: --{label} harus PascalCase, dapat: {value!r}")
                return 2
        if not FEATURE.match(a.feature):
            print(f"ERROR: --feature harus huruf kecil dipisah '/', mis. admin/items; dapat: {a.feature!r}")
            return 2
        if not (root / "domain/src/main/kotlin" / path_vals["pkg"] / "domain/error/DomainResult.kt").exists() and not a.init:
            print("ERROR: file dasar belum ada. Jalankan dulu: scaffold.py --init")
            return 2

        vals.update(
            SCREEN=a.screen,
            screenVar=lower_camel(a.screen),
            SCREEN_SNAKE=snake(a.screen),
            FEATURE_PKG=a.feature.replace("/", "."),
            ENTITY=a.entity,
            ENTITIES=plural,
            ROUTE=snake(plural).replace("_", "-"),
            USECASE=usecase,
            usecaseVar=lower_camel(usecase) + "UseCase",
        )
        path_vals.update(SCREEN=a.screen, ENTITY=a.entity, USECASE=usecase, feature=a.feature)
        print(f"[screen] {a.screen} feature={vals['FEATURE_PKG']} entity={a.entity} usecase={usecase}UseCase")
        for tmpl, rel in SCREEN_FILES:
            write(root / rel.format(**path_vals), render(tmpl, vals), a.dry_run)

    print("\nNEXT:")
    step = 1
    if a.init:
        print(f"  {step}. Pastikan dependensi Gradle (docs/tech.md §4.1):")
        print("       :domain  kotlin(\"jvm\") + `java-test-fixtures`, kotlinx-coroutines-core, javax.inject")
        print("       :data    retrofit, okhttp, kotlinx-serialization; test: kotlinx-coroutines-test")
        print("       :app     compose-bom, material3, hilt, navigation-compose, lifecycle-runtime-compose;")
        print("                test: testFixtures(project(\":domain\")), turbine, kotlinx-coroutines-test")
        step += 1
        print(f"  {step}. Tambahkan ke app/src/main/res/values/strings.xml:")
        print('       <string name="common_retry">Coba lagi</string>')
        print('       <string name="error_network">Tidak dapat terhubung ke server. Periksa koneksi Anda.</string>')
        print('       <string name="error_session_expired">Sesi berakhir, silakan login lagi</string>')
        print('       <string name="error_unknown">Terjadi kesalahan. Coba lagi.</string>')
        step += 1
    if a.screen:
        s, e, sn = a.screen, a.entity, snake(a.screen)
        print(f"  {step}. Isi semua 'TODO(skill)' (grep -rn 'TODO(skill)' {root}).")
        step += 1
        print(f"  {step}. Tambahkan ke strings.xml (Bahasa Indonesia):")
        print(f'       <string name="{sn}_title">TODO</string>')
        print(f'       <string name="{sn}_empty">TODO</string>')
        step += 1
        print(f"  {step}. Tambahkan method get{vals['ENTITIES']}() di BinLocatorApi (lihat komentar di {e}RepositoryImpl).")
        step += 1
        print(f"  {step}. Daftarkan di app/.../di/RepositoryModule.kt (bila {e}Repository baru):")
        print(f"       @Binds abstract fun bind{e}Repository(impl: {e}RepositoryImpl): {e}Repository")
        step += 1
        print(f"  {step}. Daftarkan di ui/navigation/AppNavHost.kt: {lower_camel(s)}Screen(onNavigateToDetail = ...)")
        print("       (layar admin: di dalam guard peran admin)")
        step += 1
    print(f"  {step}. cd {root} && ./gradlew test lint, lalu cek docs/ui-checklist.md untuk layar terkait.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
