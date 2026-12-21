package com.example.uchetdohodapro

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.sin

internal data class WinterSnowPatch(val center: Float, val path: Path, val shading: Brush)

/** Local melt times expose gaps between shrinking drifts, instead of fading a whole strip. */
internal fun winterSnowAmount(progress: Float, index: Int): Float {
    val stagger = (index * 7 % 13) / 12f
    val value = winterStage(progress, 0.02f + stagger * 0.22f, 0.76f + stagger * 0.22f)
    return value * value * (3f - 2f * value)
}

/** Allocated only when the card's size or density changes. No paths are rebuilt each frame. */
internal fun winterSnowCover(width: Float, height: Float, radius: Float, density: Float): List<WinterSnowPatch> {
    val left = (radius * 0.55f).coerceAtLeast(4f * density)
    val span = width - 2f * left
    val depth = minOf(9f * density, height * 0.14f)
    if (span <= 0f || depth <= 0f) return emptyList()
    val count = (span / (22f * density)).toInt().coerceIn(3, 26)
    val step = span / count
    return List(count) { index ->
        val center = left + (index + 0.5f) * step
        val half = step * 0.56f
        val top = density
        val bottom = depth * (0.66f + 0.34f * (0.5f + 0.5f * sin(index * 2.13f)))
        val path = Path().apply {
            moveTo(center - half, top)
            quadraticBezierTo(center, top * 0.15f, center + half, top)
            lineTo(center + half, bottom * 0.40f)
            quadraticBezierTo(center + half * 0.52f, bottom * 1.15f, center, bottom)
            quadraticBezierTo(center - half * 0.70f, bottom * 0.95f, center - half, bottom * 0.40f)
            close()
        }
        WinterSnowPatch(center, path, Brush.verticalGradient(
            listOf(Color.White, Color(0xFFE9F2FA), Color(0xFFA0B8CA), Color(0xFF829CAF)),
            startY = 0f, endY = bottom.coerceAtLeast(1f)))
    }
}

internal fun DrawScope.drawWinterSnow(cover: List<WinterSnowPatch>, progress: Float) {
    cover.forEachIndexed { index, patch ->
        val amount = winterSnowAmount(progress, index)
        if (amount > 0f) {
            // Both the footprint and thickness shrink. Snow stays opaque while its mass melts.
            scale(amount, amount, pivot = Offset(patch.center, 0f)) {
                translate(top = 1.4f * density) {
                    drawPath(patch.path, Color.Black.copy(alpha = 0.22f))
                }
                drawPath(patch.path, patch.shading)
            }
        }
    }
}
