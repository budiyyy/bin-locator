package id.binlocator.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import id.binlocator.domain.model.MapLayout
import id.binlocator.domain.model.Location
import id.binlocator.domain.model.RackRef
import id.binlocator.domain.model.ZoneRef
import id.binlocator.ui.preview.PreviewData
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ComponentsTest {

    @get:Rule
    val rule = createComposeRule()

    private val location = Location(ZoneRef(1, "A", "Makanan Kering"), RackRef(5, "03"), 2)

    @Test
    fun locationBadge_kodeDanDeskripsiTalkBack() {
        rule.setContent { LocationBadge(location, large = true) }
        rule.onNodeWithText("A-03-2").assertIsDisplayed()
        rule.onNodeWithContentDescription("Zona A, Rak 03, Level 2").assertIsDisplayed()
    }

    @Test
    fun confirmDialog_konfirmasiDanBatal() {
        var confirmed = 0
        var dismissed = 0
        rule.setContent {
            ConfirmDialog("Hapus?", "Yakin?", "Hapus", onConfirm = { confirmed++ }, onDismiss = { dismissed++ }, isDestructive = true)
        }
        rule.onNodeWithTag(DialogTestTags.CONFIRM).performClick()
        rule.onNodeWithTag(DialogTestTags.DISMISS).performClick()
        assertEquals(1, confirmed)
        assertEquals(1, dismissed)
    }

    @Test
    fun warehouseMap_kosongMenampilkanPesan() {
        rule.setContent { WarehouseMap(MapLayout.EMPTY) }
        rule.onNodeWithTag(WarehouseMapTestTags.EMPTY).assertIsDisplayed()
    }

    @Test
    fun warehouseMap_tujuanDideskripsikan_danTombolResetAda() {
        rule.setContent { WarehouseMap(PreviewData.map, target = location, zoomable = true) }
        rule.onNodeWithContentDescription("Denah gudang. Tujuan: zona A, rak 03").assertIsDisplayed()
        rule.onNodeWithTag(WarehouseMapTestTags.RESET).assertIsDisplayed()
    }

    @Test
    fun emptyState_denganIkon_menampilkanIkonDanAksi() {
        var clicked = 0
        rule.setContent {
            EmptyState(text = "Belum ada barang", icon = Icons.Filled.Inventory2) {
                Button(onClick = { clicked++ }) { Text("Tambah barang") }
            }
        }
        rule.onNodeWithTag(StateTestTags.ICON).assertIsDisplayed()
        rule.onNodeWithText("Tambah barang").performClick()
        assertEquals(1, clicked)
    }

    @Test
    fun errorState_selaluMenampilkanIkon() {
        rule.setContent { ErrorState(message = "Gagal", onRetry = {}) }
        rule.onNodeWithTag(StateTestTags.ICON).assertIsDisplayed()
    }

    @Test
    fun initialAvatarDanStatusLabel_menampilkanTeks() {
        rule.setContent {
            Column {
                InitialAvatar("SR")
                StatusLabel("Admin", emphasized = true)
            }
        }
        rule.onNodeWithTag(LabelTestTags.AVATAR).assertIsDisplayed()
        rule.onNodeWithText("Admin").assertIsDisplayed()
    }

    @Test
    fun locationBadgeKecil_tetapMenampilkanKode() {
        rule.setContent { LocationBadge(location) }
        rule.onNodeWithText("A-03-2").assertIsDisplayed()
    }

    @Test
    fun appTextField_errorDanLabelWajib() {
        rule.setContent { AppTextField(value = "", onValueChange = {}, label = "SKU", required = true, error = "SKU wajib diisi") }
        rule.onNodeWithText("SKU *").assertExists()
        rule.onNodeWithText("SKU wajib diisi").assertIsDisplayed()
    }
}
