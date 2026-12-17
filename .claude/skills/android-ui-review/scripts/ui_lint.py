#!/usr/bin/env python3
"""Scanner statis UI Compose untuk Bin Locator (skill android-ui-review).

Menangkap pelanggaran aturan UI yang pasti dari docs/ui-checklist.md §0 dan
android-mvvm-screen/reference/conventions.md §4. Hasilnya bahan review, bukan putusan:
periksa setiap temuan di kode sebelum dimasukkan ke laporan.

Contoh:
    python ui_lint.py                                   # seluruh mobile/app/src/main/kotlin
    python ui_lint.py mobile/app/src/main/kotlin/id/binlocator/feature/detail
    python ui_lint.py --json path/ke/File.kt

Exit code 1 bila ada temuan berprioritas error.

Aturan (id · prioritas):
    hardcoded-string  error    Teks UI ditulis langsung, bukan stringResource()
    hex-color         error    Color(0x...) di luar ui/theme
    named-color       warning  Color.Red/White/... di luar ui/theme (rusak di tema gelap)
    manual-font-size  error    fontSize / .sp di luar ui/theme
    material2         error    import androidx.compose.material.* (kecuali icons)
    icon-no-desc      warning  Icon(...) tanpa contentDescription (pakai null bila dekoratif)
    small-touch       warning  Elemen yang bisa disentuh diperkecil < 48.dp
    missing-preview   warning  *Screen.kt tanpa @PreviewLightDark atau preview fontScale = 2f
    lazy-no-key       warning  items(...) di LazyColumn tanpa key
    form-no-ime       warning  Layar berisi TextField tanpa imePadding()
    raw-dp            info     Jarak dp mentah, sebaiknya token Spacing
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from dataclasses import asdict, dataclass
from pathlib import Path

DEFAULT_ROOT = Path("mobile/app/src/main/kotlin")
SEVERITY_ORDER = {"error": 0, "warning": 1, "info": 2}

MESSAGES = {
    "hardcoded-string": "Teks UI ditulis langsung; pindahkan ke strings.xml dan pakai stringResource()",
    "hex-color": "Warna hex di layar; pakai peran MaterialTheme.colorScheme",
    "named-color": "Warna tetap (Color.X) di layar; pakai peran MaterialTheme.colorScheme agar benar di tema gelap",
    "manual-font-size": "Ukuran font manual; pakai MaterialTheme.typography",
    "material2": "Komponen Material 2; pakai androidx.compose.material3",
    "icon-no-desc": "Icon tanpa contentDescription; isi dari strings.xml, atau null bila dekoratif",
    "small-touch": "Target sentuh < 48 dp; jangan perkecil elemen yang bisa disentuh",
    "missing-preview": "Preview wajib belum lengkap (@PreviewLightDark dan @Preview(fontScale = 2f))",
    "lazy-no-key": "items() tanpa key; tambahkan key = { it.id } agar daftar stabil saat berubah",
    "form-no-ime": "Layar berisi input tanpa imePadding(); keyboard bisa menutupi input/tombol simpan",
    "raw-dp": "Jarak dp mentah; pakai token Spacing (xs 4, sm 8, md 12, lg 16, xl 24, xxl 32)",
}

SEVERITY = {
    "hardcoded-string": "error",
    "hex-color": "error",
    "named-color": "warning",
    "manual-font-size": "error",
    "material2": "error",
    "icon-no-desc": "warning",
    "small-touch": "warning",
    "missing-preview": "warning",
    "lazy-no-key": "warning",
    "form-no-ime": "warning",
    "raw-dp": "info",
}

TOKEN_DP = {4, 8, 12, 16, 24, 32}

RE_TEXT_LITERAL = re.compile(r'\bText\(\s*"((?:[^"\\]|\\.)*)"')
RE_NAMED_ARG_LITERAL = re.compile(
    r'\b(?:text|contentDescription|placeholder|label|title|confirmLabel|message)\s*=\s*"((?:[^"\\]|\\.)*)"'
)
RE_TEMPLATE = re.compile(r"\$\{[^}]*\}|\$[A-Za-z_]\w*")
RE_HEX = re.compile(r"\bColor\(\s*0x[0-9A-Fa-f]+")
RE_NAMED_COLOR = re.compile(r"\bColor\.(Red|Green|Blue|Black|White|Gray|LightGray|DarkGray|Yellow|Cyan|Magenta)\b")
RE_FONT = re.compile(r"\bfontSize\s*=|\b\d+(?:\.\d+)?\.sp\b")
RE_M2 = re.compile(r"^\s*import\s+androidx\.compose\.material\.(?!icons\b)")
RE_ICON_CALL = re.compile(r"(?<![\w.])Icon\(")
RE_ITEMS_CALL = re.compile(r"(?<![\w.])items\(")
RE_SMALL = re.compile(r"\.(?:size|height|width|requiredSize)\(\s*(\d+)\.dp")
RE_TOUCHABLE = re.compile(r"\b(?:clickable|toggleable|selectable|IconButton|IconToggleButton|onClick)\b")
RE_RAW_DP = re.compile(r"\b(?:padding|spacedBy|Spacer\s*\(\s*Modifier\.(?:height|width))\(\s*(?:[a-z]+\s*=\s*)?(\d+)\.dp")
RE_PREVIEW_START = re.compile(r"^\s*(?:@Preview|@PreviewLightDark|private\s+val\s+preview)")
RE_ANIM = re.compile(r"\b(?:animate\w*|\w*Transition|Crossfade|AnimatedContent|AnimatedVisibility)\b")
RE_COMMENT = re.compile(r"^\s*(?://|\*|/\*)")


@dataclass
class Finding:
    file: str
    line: int
    rule: str
    severity: str
    message: str
    snippet: str


def balanced_args(text: str, open_idx: int) -> str:
    """Isi argumen dari '(' di open_idx sampai ')' pasangannya (mengabaikan isi string)."""
    depth, i, in_str = 0, open_idx, False
    while i < len(text):
        ch = text[i]
        if in_str:
            if ch == "\\":
                i += 2
                continue
            if ch == '"':
                in_str = False
        elif ch == '"':
            in_str = True
        elif ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
            if depth == 0:
                return text[open_idx + 1 : i]
        i += 1
    return text[open_idx + 1 :]


def enclosing_call(text: str, offset: int) -> str:
    """Nama fungsi yang kurung bukanya mengapit offset, mis. 'animateFloat'; '' bila tidak ada."""
    depth = 0
    for i in range(offset - 1, -1, -1):
        ch = text[i]
        if ch == ")":
            depth += 1
        elif ch == "(":
            if depth == 0:
                m = re.search(r"([A-Za-z_]\w*)\s*$", text[:i])
                return m.group(1) if m else ""
            depth -= 1
    return ""


def has_user_text(literal: str) -> bool:
    """True bila literal berisi huruf di luar template ${...} (teks yang dibaca pengguna)."""
    return bool(re.search(r"[A-Za-z]", RE_TEMPLATE.sub("", literal)))


def preview_start_line(lines: list[str]) -> int:
    """Baris (0-based) awal blok preview; string di data preview tidak tampil ke pengguna."""
    for i, line in enumerate(lines):
        if RE_PREVIEW_START.match(line):
            return i
    return len(lines)


def scan_text(path: str, text: str) -> list[Finding]:
    findings: list[Finding] = []
    lines = text.splitlines()
    norm = path.replace("\\", "/")
    in_theme = "/ui/theme/" in norm
    is_screen = norm.endswith("Screen.kt")
    preview_from = preview_start_line(lines)

    def add(line_no: int, rule: str) -> None:
        snippet = lines[line_no - 1].strip() if 0 < line_no <= len(lines) else ""
        findings.append(Finding(path, line_no, rule, SEVERITY[rule], MESSAGES[rule], snippet[:140]))

    for idx, line in enumerate(lines):
        n = idx + 1
        if RE_COMMENT.match(line):
            continue
        if RE_M2.search(line):
            add(n, "material2")
        if idx < preview_from:
            for m in RE_TEXT_LITERAL.finditer(line):
                if has_user_text(m.group(1)):
                    add(n, "hardcoded-string")
            line_start = sum(len(l) + 1 for l in lines[:idx])
            for m in RE_NAMED_ARG_LITERAL.finditer(line):
                # label = "..." pada API animasi adalah label debug, bukan teks untuk pengguna.
                if m.group(0).lstrip().startswith("label") and RE_ANIM.fullmatch(enclosing_call(text, line_start + m.start())):
                    continue
                if has_user_text(m.group(1)):
                    add(n, "hardcoded-string")
        if not in_theme:
            if RE_HEX.search(line):
                add(n, "hex-color")
            if RE_NAMED_COLOR.search(line):
                add(n, "named-color")
            if RE_FONT.search(line):
                add(n, "manual-font-size")
        if RE_TOUCHABLE.search(line):
            for m in RE_SMALL.finditer(line):
                if int(m.group(1)) < 48:
                    add(n, "small-touch")
                    break
        for m in RE_RAW_DP.finditer(line):
            if int(m.group(1)) in TOKEN_DP and "Spacing." not in line:
                add(n, "raw-dp")
                break

    # Pola multi-baris: Icon(...) dan items(...).
    starts = [0]
    for line in lines:
        starts.append(starts[-1] + len(line) + 1)

    def line_of(offset: int) -> int:
        lo, hi = 0, len(starts) - 1
        while lo < hi:
            mid = (lo + hi + 1) // 2
            if starts[mid] <= offset:
                lo = mid
            else:
                hi = mid - 1
        return lo + 1

    for m in RE_ICON_CALL.finditer(text):
        args = balanced_args(text, m.end() - 1)
        # Argumen posisi kedua juga dianggap contentDescription (Icon(icon, null)).
        positional = [a for a in split_top_level(args) if not re.match(r"\s*\w+\s*=(?!=)", a)]
        if "contentDescription" not in args and len(positional) < 2:
            add(line_of(m.start()), "icon-no-desc")

    if "LazyColumn" in text or "LazyRow" in text:
        for m in RE_ITEMS_CALL.finditer(text):
            args = balanced_args(text, m.end() - 1)
            parts = split_top_level(args)
            if "key" not in args and parts and not re.fullmatch(r"\s*\d+\s*|\s*count\s*=.*", parts[0]):
                add(line_of(m.start()), "lazy-no-key")

    if is_screen:
        if "@PreviewLightDark" not in text or not re.search(r"fontScale\s*=\s*2(\.0)?f", text):
            add(1, "missing-preview")
        if re.search(r"\b(?:OutlinedTextField|TextField|AppTextField)\(", text) and "imePadding" not in text:
            add(1, "form-no-ime")

    return findings


def split_top_level(args: str) -> list[str]:
    """Pisahkan argumen di level teratas (koma di luar kurung/string/lambda)."""
    parts, depth, cur, in_str, i = [], 0, [], False, 0
    while i < len(args):
        ch = args[i]
        if in_str:
            cur.append(ch)
            if ch == "\\" and i + 1 < len(args):
                cur.append(args[i + 1])
                i += 2
                continue
            if ch == '"':
                in_str = False
        elif ch == '"':
            in_str = True
            cur.append(ch)
        elif ch in "([{":
            depth += 1
            cur.append(ch)
        elif ch in ")]}":
            depth -= 1
            cur.append(ch)
        elif ch == "," and depth == 0:
            parts.append("".join(cur))
            cur = []
        else:
            cur.append(ch)
        i += 1
    if "".join(cur).strip():
        parts.append("".join(cur))
    return parts


def collect_files(targets: list[Path]) -> list[Path]:
    files: list[Path] = []
    for t in targets:
        if t.is_file() and t.suffix == ".kt":
            files.append(t)
        elif t.is_dir():
            files.extend(sorted(p for p in t.rglob("*.kt") if "/test" not in p.as_posix().split("/src/")[-1][:12]))
    return files


def scan_paths(targets: list[Path]) -> list[Finding]:
    out: list[Finding] = []
    for f in collect_files(targets):
        out.extend(scan_text(f.as_posix(), f.read_text(encoding="utf-8")))
    out.sort(key=lambda x: (SEVERITY_ORDER[x.severity], x.file, x.line))
    return out


def to_markdown(findings: list[Finding], scanned: int) -> str:
    counts = {s: sum(1 for f in findings if f.severity == s) for s in SEVERITY_ORDER}
    lines = [
        f"# ui_lint: {scanned} file dipindai",
        "",
        f"error: {counts['error']} · warning: {counts['warning']} · info: {counts['info']}",
        "",
    ]
    if not findings:
        lines.append("Tidak ada temuan.")
        return "\n".join(lines)
    lines += ["| Prioritas | Aturan | Lokasi | Pesan | Kode |", "| --- | --- | --- | --- | --- |"]
    for f in findings:
        snippet = f.snippet.replace("|", "\\|")
        lines.append(f"| {f.severity} | {f.rule} | {f.file}:{f.line} | {f.message} | `{snippet}` |")
    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")  # konsol Windows
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("paths", nargs="*", type=Path, help=f"file/folder .kt (default: {DEFAULT_ROOT})")
    ap.add_argument("--json", action="store_true", help="keluaran JSON")
    a = ap.parse_args(argv)

    targets = a.paths or [DEFAULT_ROOT]
    missing = [t for t in targets if not t.exists()]
    if missing:
        print(f"ERROR: tidak ditemukan: {', '.join(map(str, missing))}", file=sys.stderr)
        return 2
    files = collect_files(targets)
    findings = scan_paths(targets)
    if a.json:
        print(json.dumps({"scanned": len(files), "findings": [asdict(f) for f in findings]}, ensure_ascii=False, indent=2))
    else:
        print(to_markdown(findings, len(files)))
    return 1 if any(f.severity == "error" for f in findings) else 0


if __name__ == "__main__":
    sys.exit(main())
