"""Test untuk ui_lint.py dan screen_audit.py.

Jalankan: python -m unittest discover -s .claude/skills/android-ui-review/scripts -p "test_*.py"
"""
import contextlib
import io
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))

import screen_audit  # noqa: E402
import ui_lint  # noqa: E402


def rules(path: str, code: str) -> list[str]:
    return [f.rule for f in ui_lint.scan_text(path, code)]


SCREEN = "mobile/app/src/main/kotlin/id/binlocator/feature/x/XScreen.kt"
OTHER = "mobile/app/src/main/kotlin/id/binlocator/feature/x/Komponen.kt"
THEME = "mobile/app/src/main/kotlin/id/binlocator/ui/theme/Color.kt"


class UiLintTest(unittest.TestCase):
    def test_string_hardcode_terdeteksi_tapi_template_dan_resource_tidak(self):
        code = '\n'.join([
            'Text("Simpan barang")',
            'Text("${item.zone.code}-${item.rack.code}")',
            'Text(stringResource(R.string.common_save))',
            'Icon(Icons.Filled.Add, contentDescription = "Tambah")',
        ])
        self.assertEqual(rules(OTHER, code).count("hardcoded-string"), 2)

    def test_string_di_blok_preview_diabaikan(self):
        code = 'Text(stringResource(R.string.a))\n@PreviewLightDark\n@Composable\nprivate fun P() { Text("Contoh") }\n'
        self.assertNotIn("hardcoded-string", rules(OTHER, code))

    def test_warna_dan_font_manual_kecuali_di_theme(self):
        code = 'val c = Color(0xFF112233)\nText(x, fontSize = 18.sp)\nval w = Color.White'
        got = rules(OTHER, code)
        self.assertIn("hex-color", got)
        self.assertIn("manual-font-size", got)
        self.assertIn("named-color", got)
        self.assertEqual(rules(THEME, code), [])

    def test_material2_tapi_icons_boleh(self):
        code = 'import androidx.compose.material.Button\nimport androidx.compose.material.icons.Icons'
        self.assertEqual(rules(OTHER, code), ["material2"])

    def test_icon_tanpa_description_multibaris(self):
        bad = 'Icon(\n    imageVector = Icons.Filled.Add,\n    modifier = Modifier,\n)'
        ok_named = 'Icon(\n    Icons.Filled.Add,\n    contentDescription = null,\n)'
        ok_positional = 'Icon(Icons.Filled.Add, null)'
        self.assertEqual(rules(OTHER, bad), ["icon-no-desc"])
        self.assertEqual(rules(OTHER, ok_named), [])
        self.assertEqual(rules(OTHER, ok_positional), [])

    def test_target_sentuh_kecil(self):
        self.assertIn("small-touch", rules(OTHER, 'IconButton(onClick = {}, modifier = Modifier.size(32.dp)) {}'))
        self.assertNotIn("small-touch", rules(OTHER, 'Box(Modifier.size(32.dp))'))
        self.assertNotIn("small-touch", rules(OTHER, 'IconButton(onClick = {}, modifier = Modifier.size(56.dp)) {}'))

    def test_items_tanpa_key(self):
        bad = 'LazyColumn {\n    items(state.items) { Text(it.name) }\n}'
        ok = 'LazyColumn {\n    items(state.items, key = { it.id }) { }\n}'
        self.assertIn("lazy-no-key", rules(OTHER, bad))
        self.assertNotIn("lazy-no-key", rules(OTHER, ok))

    def test_screen_wajib_preview_dan_imepadding(self):
        code = '@Preview\n@Composable\nfun XScreen() { OutlinedTextField(value = "", onValueChange = {}) }'
        got = rules(SCREEN, code)
        self.assertIn("missing-preview", got)
        self.assertIn("form-no-ime", got)
        complete = '@PreviewLightDark\n@Preview(fontScale = 2f)\nfun XScreen() { Column(Modifier.imePadding()) { AppTextField() } }'
        self.assertEqual(rules(SCREEN, complete), [])

    def test_dp_mentah_info(self):
        self.assertIn("raw-dp", rules(OTHER, 'Column(Modifier.padding(16.dp)) {}'))
        self.assertNotIn("raw-dp", rules(OTHER, 'Column(Modifier.padding(Spacing.lg)) {}'))
        self.assertNotIn("raw-dp", rules(OTHER, 'Box(Modifier.padding(3.dp))'))

    def test_label_animasi_bukan_teks_pengguna(self):
        code = 'val t = rememberInfiniteTransition(label = "blink")\nval a = t.animateFloat(\n    initialValue = 1f,\n    label = "blinkAlpha",\n)'
        self.assertNotIn("hardcoded-string", rules(OTHER, code))
        self.assertIn("hardcoded-string", rules(OTHER, 'OutlinedTextField(value = v, label = "Nama")'))

    def test_komentar_diabaikan(self):
        self.assertEqual(rules(OTHER, '// Text("Contoh") Color(0xFF000000)'), [])

    def test_exit_code_error(self):
        tmp = Path(__file__).parent / "_tmp_lint_case.kt"
        tmp.write_text('Text("Halo")', encoding="utf-8")
        try:
            with contextlib.redirect_stdout(io.StringIO()):
                self.assertEqual(ui_lint.main([str(tmp)]), 1)
        finally:
            tmp.unlink()


DUMP = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>
<hierarchy rotation="0">
  <node class="android.widget.FrameLayout" package="id.binlocator" bounds="[0,0][1080,1920]" clickable="false" enabled="true" text="" content-desc="">
    <node class="android.view.View" package="id.binlocator" bounds="[0,100][1080,247]" clickable="true" enabled="true" text="" content-desc="">
      <node class="android.widget.TextView" package="id.binlocator" bounds="[40,120][600,200]" clickable="false" enabled="true" text="Mi Instan" content-desc="" />
    </node>
    <node class="android.widget.Button" package="id.binlocator" bounds="[900,120][984,204]" clickable="true" enabled="true" text="" content-desc="" />
    <node class="android.widget.Button" package="id.binlocator" bounds="[900,300][1047,447]" clickable="true" enabled="true" text="" content-desc="Hapus teks" />
    <node class="android.widget.Button" package="com.android.systemui" bounds="[0,0][10,10]" clickable="true" enabled="true" text="" content-desc="" />
  </node>
</hierarchy>"""


class ScreenAuditTest(unittest.TestCase):
    def test_parse_density_override_menang(self):
        self.assertEqual(screen_audit.parse_density("Physical density: 420\nOverride density: 480"), 480)
        self.assertEqual(screen_audit.parse_density("Physical density: 420"), 420)

    def test_audit_target_kecil_dan_tanpa_label(self):
        nodes = screen_audit.parse_nodes(DUMP, "id.binlocator")
        result = screen_audit.audit(nodes, 420)  # 2.625 px/dp
        self.assertEqual(result["touchable"], 3)  # elemen systemui diabaikan
        small = [(w, h) for _, w, h in result["small"]]
        self.assertEqual(small, [(32, 32)])  # tombol 84px = 32dp
        unlabeled = [n.bounds for n, _, _ in result["unlabeled"]]
        self.assertEqual(unlabeled, [(900, 120, 984, 204)])  # baris daftar punya label dari turunannya

    def test_markdown_berisi_bagian(self):
        nodes = screen_audit.parse_nodes(DUMP, "id.binlocator")
        md = screen_audit.to_markdown(screen_audit.audit(nodes, 420), "shot.png", "1.0")
        self.assertIn("Target sentuh < 48 dp (1)", md)
        self.assertIn("tanpa label TalkBack (1)", md)


if __name__ == "__main__":
    unittest.main()
