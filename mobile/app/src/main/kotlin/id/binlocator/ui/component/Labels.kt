package id.binlocator.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.binlocator.ui.theme.Spacing

object LabelTestTags {
    const val AVATAR = "label:avatar"
    const val STATUS = "label:status"
}

/** Inisial untuk avatar: "Siti Rahma" → "SR", "admin" → "A", "" → "?". */
fun initialsOf(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

/**
 * Avatar bulat berisi kode/inisial (zona "A", pengguna "SR") sebagai penanda visual baris daftar.
 * Dekoratif bagi TalkBack: informasinya sudah dibacakan dari teks baris.
 */
@Composable
fun InitialAvatar(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.size(40.dp).testTag(LabelTestTags.AVATAR).clearAndSetSemantics { },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/**
 * Label status yang tidak bisa disentuh (peran, jumlah barang). Berbeda dari Chip agar tidak terlihat
 * seperti tombol. [emphasized] memakai warna primer untuk status yang perlu menonjol (mis. Admin).
 */
@Composable
fun StatusLabel(
    text: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (emphasized) colors.primaryContainer else colors.surfaceContainerHighest,
        contentColor = if (emphasized) colors.onPrimaryContainer else colors.onSurfaceVariant,
        modifier = modifier.testTag(LabelTestTags.STATUS),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
        )
    }
}
