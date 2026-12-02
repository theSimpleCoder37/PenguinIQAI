package com.penguiniq.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pixel-level guard for the two Chat hero animations.
 *
 * Parsing succeeds even when every shape group is empty, so layer-count and
 * bounds assertions alone cannot catch the "only the glow is visible" bug. This
 * test rasterises the same assets with LottieDrawable and checks that real
 * pixels, including the character region, are opaque.
 */
@RunWith(AndroidJUnit4::class)
class ChatLottieRenderTest {

    private data class RenderStats(
        val visiblePixels: Int,
        val characterPixels: Int,
        val minX: Int,
        val minY: Int,
        val maxX: Int,
        val maxY: Int,
    )

    @Test
    fun both_chat_heroes_draw_visible_pixels() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val assets = listOf(
            "chat-answer-no-subject.lottie" to 21,
            "chat-answer-subject-selected.lottie" to 14,
        )

        assets.forEach { (asset, expectedLayers) ->
            val composition = LottieCompositionFactory.fromAssetSync(context, asset).value
            requireNotNull(composition) { "$asset did not parse" }
            assertEquals("$asset layer count", expectedLayers, composition.layers.size)

            listOf(0f, 30f, 60f, 120f).forEach { frame ->
                val stats = render(composition, frame)
                Log.i(
                    "ChatLottieRenderTest",
                    "$asset frame=$frame visible=${stats.visiblePixels} " +
                        "character=${stats.characterPixels} " +
                        "bbox=${stats.minX},${stats.minY}-${stats.maxX},${stats.maxY}",
                )
                assertTrue(
                    "$asset frame=$frame drew only ${stats.visiblePixels} visible pixels",
                    stats.visiblePixels > 20_000,
                )
                if (asset == "chat-answer-subject-selected.lottie" && frame == 30f) {
                    assertTrue(
                        "$asset frame=$frame character area drew only ${stats.characterPixels} pixels",
                        stats.characterPixels > 5_000,
                    )
                }
            }
        }
    }

    private fun render(composition: LottieComposition, frame: Float): RenderStats {
        val size = 500
        val drawable = LottieDrawable().apply {
            this.composition = composition
            setBounds(0, 0, size, size)
            progress = frame / 144f
        }
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        bitmap.eraseColor(Color.TRANSPARENT)
        drawable.draw(canvas)

        val pixels = IntArray(size * size)
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
        var visible = 0
        var character = 0
        var minX = size
        var minY = size
        var maxX = -1
        var maxY = -1
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (Color.alpha(pixels[y * size + x]) <= 8) continue
                visible++
                if (minX > x) minX = x
                if (maxX < x) maxX = x
                if (minY > y) minY = y
                if (maxY < y) maxY = y
                if (x in 20 until 270 && y in 100 until 360) character++
            }
        }
        bitmap.recycle()
        return RenderStats(visible, character, minX, minY, maxX, maxY)
    }
}