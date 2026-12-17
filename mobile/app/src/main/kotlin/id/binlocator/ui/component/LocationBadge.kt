package id.binlocator.ui.component

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import id.binlocator.R
import id.binlocator.domain.model.Location
import id.binlocator.ui.theme.Spacing

object LocationBadgeTestTags {
    const val CODE = "location:code"
}

/**
 * Kode lokasi `A-03-2`. [large] = `displayLarge` tebal warna `primary` (Detail); selain itu `titleMedium`
 * dalam pil tonal `primaryContainer` supaya mudah ditemukan mata saat memindai daftar.
 * Versi besar mengecil otomatis bila tidak muat (font sistem 200%), tidak pernah terpotong.
 * TalkBack membaca per bagian: "Zona A, Rak 03, Level 2".
 */
@Composable
fun LocationBadge(
    location: Location,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    val description = stringResource(R.string.location_a11y, location.zone.code, location.rack.code, location.level)
    val typography = MaterialTheme.typography
    val base = if (large) typography.displayLarge else typography.titleMedium
    val style = base.copy(
        fontWeight = FontWeight.Bold,
        color = if (large) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
    )
    val text: @Composable (Modifier) -> Unit = { textModifier ->
        BasicText(
            text = location.code,
            style = style,
            maxLines = 1,
            softWrap = false,
            autoSize = if (large) {
            TextAutoSize.StepBased(minFontSize = typography.headlineSmall.fontSize, maxFontSize = base.fontSize)
            } else {
            null
            },
            modifier = textModifier
            .testTag(LocationBadgeTestTags.CODE)
            .semantics { contentDescription = description },
        )
    }
    if (large) {
        text(modifier)
    } else {
        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer, modifier = modifier) {
            text(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs))
        }
    }
}
