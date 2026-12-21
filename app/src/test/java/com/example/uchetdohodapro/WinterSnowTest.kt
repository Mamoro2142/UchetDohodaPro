package com.example.uchetdohodapro

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WinterSnowTest {
    private fun render(progress: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(360, 80, Bitmap.Config.ARGB_8888)
        val cover = winterSnowCover(360f, 80f, 22f, 1f)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), Size(360f, 80f)) {
            drawWinterSnow(cover, progress)
        }
        return bitmap
    }

    @Test fun snowMeltsAsOpaqueSeparatedPatchesRatherThanWholeStripFade() {
        val full = render(1f)
        val middle = render(0.55f)
        val low = render(0.30f)
        val empty = render(0f)
        fun opaqueSnow(bitmap: Bitmap): Int = (0 until bitmap.width).sumOf { x ->
            (0 until bitmap.height).count { y ->
                val color = bitmap.getPixel(x, y)
                AndroidColor.alpha(color) >= 240 && AndroidColor.red(color) >= 120
            }
        }
        assertTrue(opaqueSnow(full) > opaqueSnow(middle))
        assertTrue(opaqueSnow(middle) > opaqueSnow(low))
        assertTrue(opaqueSnow(low) > 0)
        assertEquals(0, opaqueSnow(empty))
        val gaps = (30 until 330).count { x -> AndroidColor.alpha(middle.getPixel(x, 1)) == 0 }
        assertTrue("Intermediate snow must open visible gaps", gaps > 10)
        full.recycle(); middle.recycle(); low.recycle(); empty.recycle()
    }

    @Test fun patchesHaveDifferentMeltTimesAndSafeEndpoints() {
        val values = (0..25).map { winterSnowAmount(0.5f, it) }
        assertTrue(values.maxOrNull()!! - values.minOrNull()!! > 0.15f)
        for (index in 0..25) {
            assertEquals(0f, winterSnowAmount(-1f, index), 0f)
            assertEquals(1f, winterSnowAmount(2f, index), 0f)
        }
        assertTrue(winterSnowCover(0f, 80f, 22f, 1f).isEmpty())
    }
}
