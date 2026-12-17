#!/usr/bin/env python3
"""Audit layar yang sedang tampil di emulator/HP lewat adb (skill android-ui-review).

Menyimpan screenshot + dump hierarki UI, lalu melaporkan:
  - elemen yang bisa disentuh tetapi < 48 dp (lebar atau tinggi)  → target sentuh terlalu kecil
  - elemen yang bisa disentuh tanpa teks/contentDescription         → tidak terbaca TalkBack
  - jumlah elemen yang bisa disentuh & teks, density, font scale

Contoh:
    python screen_audit.py --out C:/scratch/audit            # layar yang sedang tampil
    python screen_audit.py --xml dump.xml --density 420      # analisis file dump tanpa perangkat

adb dicari di ANDROID_HOME / ANDROID_SDK_ROOT / %LOCALAPPDATA%/Android/Sdk (platform-tools), lalu PATH.
Paket aplikasi bisa dibatasi dengan --package (default id.binlocator); elemen sistem diabaikan.
"""
from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path

MIN_DP = 48
RE_BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


@dataclass
class Node:
    cls: str
    text: str
    desc: str
    resource_id: str
    bounds: tuple[int, int, int, int]
    touchable: bool
    label: str  # teks/desc gabungan dari node ini dan turunannya

    @property
    def size_px(self) -> tuple[int, int]:
        x1, y1, x2, y2 = self.bounds
        return x2 - x1, y2 - y1


def find_adb() -> str | None:
    candidates = []
    for env in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        if os.environ.get(env):
            candidates.append(Path(os.environ[env]) / "platform-tools")
    if os.environ.get("LOCALAPPDATA"):
        candidates.append(Path(os.environ["LOCALAPPDATA"]) / "Android" / "Sdk" / "platform-tools")
    candidates.append(Path.home() / "Library" / "Android" / "sdk" / "platform-tools")
    for c in candidates:
        for name in ("adb.exe", "adb"):
            if (c / name).exists():
                return str(c / name)
    return shutil.which("adb")


def adb(adb_path: str, *args: str, binary: bool = False) -> bytes | str:
    out = subprocess.run([adb_path, *args], capture_output=True, check=True, timeout=60)
    return out.stdout if binary else out.stdout.decode("utf-8", "replace")


def parse_density(wm_output: str) -> int:
    """Ambil density dari `adb shell wm density` (Override menang atas Physical)."""
    override = re.search(r"Override density:\s*(\d+)", wm_output)
    physical = re.search(r"Physical density:\s*(\d+)", wm_output)
    m = override or physical
    return int(m.group(1)) if m else 160


def parse_nodes(xml_text: str, package: str | None) -> list[Node]:
    root = ET.fromstring(xml_text)
    nodes: list[Node] = []

    def label_of(el: ET.Element) -> str:
        parts = []
        for e in el.iter("node"):
            for key in ("text", "content-desc"):
                v = (e.get(key) or "").strip()
                if v:
                    parts.append(v)
        return " · ".join(parts)

    for el in root.iter("node"):
        if package and el.get("package") and el.get("package") != package:
            continue
        m = RE_BOUNDS.match(el.get("bounds") or "")
        if not m:
            continue
        touchable = any(el.get(k) == "true" for k in ("clickable", "long-clickable", "checkable"))
        nodes.append(
            Node(
                cls=el.get("class") or "",
                text=(el.get("text") or "").strip(),
                desc=(el.get("content-desc") or "").strip(),
                resource_id=el.get("resource-id") or "",
                bounds=tuple(int(g) for g in m.groups()),  # type: ignore[arg-type]
                touchable=touchable and el.get("enabled") != "false",
                label=label_of(el),
            )
        )
    return nodes


def audit(nodes: list[Node], density: int) -> dict:
    scale = density / 160
    small, unlabeled = [], []
    for n in nodes:
        if not n.touchable:
            continue
        w, h = n.size_px
        wdp, hdp = round(w / scale), round(h / scale)
        if w == 0 or h == 0:
            continue
        if wdp < MIN_DP or hdp < MIN_DP:
            small.append((n, wdp, hdp))
        if not n.label:
            unlabeled.append((n, wdp, hdp))
    return {
        "density": density,
        "touchable": sum(1 for n in nodes if n.touchable),
        "texts": sum(1 for n in nodes if n.text),
        "small": small,
        "unlabeled": unlabeled,
    }


def describe(n: Node) -> str:
    name = n.label or n.resource_id or n.cls.rsplit(".", 1)[-1]
    return name[:60]


def to_markdown(result: dict, screenshot: str | None, font_scale: str | None) -> str:
    lines = ["# screen_audit", ""]
    if screenshot:
        lines.append(f"Screenshot: {screenshot}")
    lines.append(
        f"Density: {result['density']} dpi · font scale: {font_scale or '?'} · "
        f"elemen bisa disentuh: {result['touchable']} · elemen teks: {result['texts']}"
    )
    lines.append("")
    lines.append(f"## Target sentuh < {MIN_DP} dp ({len(result['small'])})")
    if result["small"]:
        lines += ["| Elemen | Ukuran (dp) | Bounds px |", "| --- | --- | --- |"]
        for n, w, h in result["small"]:
            lines.append(f"| {describe(n)} | {w}×{h} | {n.bounds} |")
    else:
        lines.append("Tidak ada.")
    lines.append("")
    lines.append(f"## Bisa disentuh tanpa label TalkBack ({len(result['unlabeled'])})")
    if result["unlabeled"]:
        lines += ["| Elemen | Ukuran (dp) | Bounds px |", "| --- | --- | --- |"]
        for n, w, h in result["unlabeled"]:
            lines.append(f"| {describe(n)} | {w}×{h} | {n.bounds} |")
    else:
        lines.append("Tidak ada.")
    lines.append("")
    lines.append("Lihat screenshot untuk menilai hierarki, kepadatan, dan keterbacaan; angka di atas tidak menggantikannya.")
    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")  # konsol Windows
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--out", type=Path, help="folder untuk screenshot.png & ui.xml")
    ap.add_argument("--xml", type=Path, help="analisis file dump uiautomator yang sudah ada (tanpa perangkat)")
    ap.add_argument("--density", type=int, help="density dpi (wajib bersama --xml bila tanpa perangkat)")
    ap.add_argument("--package", default="id.binlocator", help="paket aplikasi (kosongkan untuk semua)")
    ap.add_argument("--serial", help="serial perangkat bila lebih dari satu")
    a = ap.parse_args(argv)
    package = a.package or None

    if a.xml:
        nodes = parse_nodes(a.xml.read_text(encoding="utf-8"), package)
        print(to_markdown(audit(nodes, a.density or 160), None, None))
        return 0

    adb_path = find_adb()
    if not adb_path:
        print("ERROR: adb tidak ditemukan. Set ANDROID_HOME atau tambahkan platform-tools ke PATH.", file=sys.stderr)
        return 2
    base = [adb_path] + (["-s", a.serial] if a.serial else [])
    run = lambda *args, binary=False: adb(base[0], *base[1:], *args, binary=binary)  # noqa: E731
    try:
        devices = [l for l in str(run("devices")).splitlines()[1:] if l.strip().endswith("device")]
        if not devices:
            print("ERROR: tidak ada perangkat/emulator yang terhubung (adb devices).", file=sys.stderr)
            return 2
        density = a.density or parse_density(str(run("shell", "wm", "density")))
        font_scale = str(run("shell", "settings", "get", "system", "font_scale")).strip()
        run("shell", "uiautomator", "dump", "/sdcard/ui_audit.xml")
        xml_text = str(run("exec-out", "cat", "/sdcard/ui_audit.xml"))
        png = run("exec-out", "screencap", "-p", binary=True)
    except subprocess.CalledProcessError as e:
        print(f"ERROR adb: {e.stderr.decode('utf-8', 'replace') if e.stderr else e}", file=sys.stderr)
        return 2

    screenshot = None
    if a.out:
        a.out.mkdir(parents=True, exist_ok=True)
        (a.out / "ui.xml").write_text(xml_text, encoding="utf-8")
        shot = a.out / "screenshot.png"
        shot.write_bytes(png)  # type: ignore[arg-type]
        screenshot = shot.as_posix()

    start = xml_text.find("<?xml")
    nodes = parse_nodes(xml_text[start:] if start >= 0 else xml_text, package)
    print(to_markdown(audit(nodes, density), screenshot, font_scale))
    return 0


if __name__ == "__main__":
    sys.exit(main())
