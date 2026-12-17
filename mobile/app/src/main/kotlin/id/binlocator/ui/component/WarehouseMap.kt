package id.binlocator.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.binlocator.R
import id.binlocator.domain.model.GridArea
import id.binlocator.domain.model.Location
import id.binlocator.domain.model.MapLayout
import id.binlocator.ui.theme.Spacing

object WarehouseMapTestTags {
    const val MAP = "map:canvas"
    const val RESET = "map:reset"
    const val EMPTY = "map:empty"
}

/**
 * Denah gudang (tech.md §4.6). Zona `surfaceVariant`, zona tujuan `primaryContainer`, rak `outline`,
 * rak tujuan `primary` berkedip pelan + label kode + cincin (tidak hanya warna).
 *
 * @param target lokasi tujuan yang disorot (Detail).
 * @param editingArea area zona yang sedang diedit (form zona); zona lain yang bertumpuk diberi warna `error`.
 * @param editingZoneId id zona yang sedang diedit, agar posisi lamanya tidak ikut digambar.
 * @param selectableArea area zona tempat sel boleh dipilih (form rak).
 * @param selectedCell sel terpilih (form rak).
 * @param onCellClick bila diisi, sel bisa diketuk (form rak).
 * @param zoomable aktifkan pinch-zoom & geser beserta tombol "Reset tampilan".
 * @param maxHeight tinggi maksimum denah (pratinjau), supaya denah tidak mendorong konten lain ke bawah.
 */
@Composable
fun WarehouseMap(
    layout: MapLayout,
    modifier: Modifier = Modifier,
    target: Location? = null,
    editingArea: GridArea? = null,
    editingZoneId: Long? = null,
    selectableArea: GridArea? = null,
    selectedCell: Pair<Int, Int>? = null,
    onCellClick: ((x: Int, y: Int) -> Unit)? = null,
    zoomable: Boolean = false,
    maxHeight: Dp = Dp.Unspecified,
) {
    val cols = maxOf(layout.cols, editingArea?.right ?: 0, selectedCell?.first?.plus(1) ?: 0, selectableArea?.right ?: 0)
    val rows = maxOf(layout.rows, editingArea?.bottom ?: 0, selectedCell?.second?.plus(1) ?: 0, selectableArea?.bottom ?: 0)

    if (cols <= 0 || rows <= 0) {
        Box(modifier.fillMaxWidth().heightIn(min = 96.dp).testTag(WarehouseMapTestTags.EMPTY), Alignment.Center) {
            Text(stringResource(R.string.map_empty), style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    val description = if (target != null) {
        stringResource(R.string.map_target_a11y, target.zone.code, target.rack.code)
    } else {
        stringResource(R.string.map_a11y, layout.zones.size)
    }

    val blinkAlpha = if (target != null) {
        val transition = rememberInfiniteTransition(label = "blink")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "blinkAlpha",
        ).value
    } else {
        1f
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val ratio = (cols.toFloat() / rows).coerceIn(0.5f, 4f)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .then(if (maxHeight != Dp.Unspecified) Modifier.widthIn(max = maxHeight * ratio) else Modifier)
                .fillMaxWidth()
                .aspectRatio(ratio)
                .clipToBounds()
                .semantics { contentDescription = description }
                .testTag(WarehouseMapTestTags.MAP),
        ) {
            val gestures = when {
                zoomable -> Modifier.pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale == 1f) Offset.Zero else offset + pan
                    }
                }
                onCellClick != null -> Modifier.pointerInput(cols, rows) {
                    detectTapGestures { pos ->
                        val cell = minOf(size.width.toFloat() / cols, size.height.toFloat() / rows)
                        val x = (pos.x / cell).toInt()
                        val y = (pos.y / cell).toInt()
                        if (x in 0 until cols && y in 0 until rows) onCellClick(x, y)
                    }
                }
                else -> Modifier
            }
            Canvas(
                Modifier
                    .fillMaxSize()
                    .then(gestures)
                    .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
            ) {
                val cell = minOf(size.width / cols, size.height / rows)
                val corner = CornerRadius(cell * 0.12f)

                // Zona
                layout.zones.filter { it.id != editingZoneId }.forEach { zone ->
                    val isTarget = target?.zone?.id == zone.id
                    val overlaps = editingArea?.overlaps(zone.area) == true
                    val fill = when {
                        overlaps -> colors.errorContainer
                        isTarget -> colors.primaryContainer
                        else -> colors.surfaceVariant
                    }
                    val stroke = if (overlaps) colors.error else colors.outline
                    drawArea(zone.area, cell, fill, stroke, corner)
                    drawLabel(textMeasurer, zone.code, zone.area.x, zone.area.y, cell, labelStyle.copy(color = colors.onSurfaceVariant))
                }

                // Zona yang sedang diedit
                editingArea?.let { area ->
                    drawArea(area, cell, colors.primaryContainer, colors.primary, corner, strokeWidth = 3.dp.toPx())
                }
                selectableArea?.let { area ->
                    drawRoundRect(
                        color = colors.primary,
                        topLeft = Offset(area.x * cell, area.y * cell),
                        size = Size(area.width * cell, area.height * cell),
                        cornerRadius = corner,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }

                // Rak
                layout.zones.forEach { zone ->
                    zone.racks.forEach { rack ->
                        val isTarget = target?.rack?.id == rack.id
                        val inset = cell * 0.15f
                        val topLeft = Offset(rack.x * cell + inset, rack.y * cell + inset)
                        val rackSize = Size(cell - inset * 2, cell - inset * 2)
                        if (isTarget) {
                            drawRoundRect(colors.primary.copy(alpha = blinkAlpha), topLeft, rackSize, corner)
                            drawRoundRect(
                                color = colors.primary,
                                topLeft = Offset(rack.x * cell + inset / 3, rack.y * cell + inset / 3),
                                size = Size(cell - inset * 2 / 3, cell - inset * 2 / 3),
                                cornerRadius = corner,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                            drawCentered(
                                textMeasurer, rack.code, rack.x, rack.y, cell,
                                labelStyle.copy(color = colors.onPrimary, fontWeight = FontWeight.Bold),
                            )
                        } else {
                            drawRoundRect(colors.outline, topLeft, rackSize, corner)
                            if (cell >= 28.dp.toPx()) {
                                drawCentered(textMeasurer, rack.code, rack.x, rack.y, cell, labelStyle.copy(color = colors.surface))
                            }
                        }
                    }
                }

                // Sel terpilih (form rak)
                selectedCell?.let { (x, y) ->
                    val inset = cell * 0.1f
                    drawRoundRect(
                        color = colors.primary,
                        topLeft = Offset(x * cell + inset, y * cell + inset),
                        size = Size(cell - inset * 2, cell - inset * 2),
                        cornerRadius = corner,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }
        }
        if (zoomable) {
            TextButton(
                onClick = {
                    scale = 1f
                    offset = Offset.Zero
                },
                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp).testTag(WarehouseMapTestTags.RESET),
            ) {
                Icon(Icons.Filled.CenterFocusStrong, contentDescription = null)
                Text(stringResource(R.string.map_reset), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun DrawScope.drawArea(
    area: GridArea,
    cell: Float,
    fill: Color,
    stroke: Color,
    corner: CornerRadius,
    strokeWidth: Float = 1.dp.toPx(),
) {
    val topLeft = Offset(area.x * cell, area.y * cell)
    val size = Size(area.width * cell, area.height * cell)
    drawRoundRect(fill, topLeft, size, corner)
    drawRoundRect(stroke, topLeft, size, corner, style = Stroke(width = strokeWidth))
}

private fun DrawScope.drawLabel(measurer: TextMeasurer, text: String, x: Int, y: Int, cell: Float, style: TextStyle) {
    val pad = Spacing.xs.toPx()
    drawText(measurer, text, topLeft = Offset(x * cell + pad, y * cell + pad), style = style)
}

private fun DrawScope.drawCentered(measurer: TextMeasurer, text: String, x: Int, y: Int, cell: Float, style: TextStyle) {
    val result = measurer.measure(text, style)
    val left = x * cell + (cell - result.size.width) / 2
    val top = y * cell + (cell - result.size.height) / 2
    drawText(result, topLeft = Offset(left, top))
}
