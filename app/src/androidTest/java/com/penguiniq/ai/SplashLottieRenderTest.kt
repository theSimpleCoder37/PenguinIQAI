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
 * UI-13 pixel guard for the full-bleed splash. The composition fills its frame
 * with a dark background layer, so "alpha > 0" proves nothing; this test
 * compares against that background colour and proves the penguin is drawn in
 * the central safe area at the frames the splash actually shows.
 */
@RunWith(AndroidJUnit4::class)
class SplashLottieRenderTest {

    private data class RenderStats(
        val width: Int,
        val height: Int,
        val background: Int,
        val foreground: Int,
        val centralForeground: Int,
        val centralMinY: Int,
        val centralMaxY: Int,
    )

    @Test
    fun splash_draws_the_penguin_inside_the_central_safe_area() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val composition = LottieCompositionFactory.fromAssetSync(context, "splash.lottie").value
        requireNotNull(composition) { "splash.lottie did not parse" }
        assertEquals("splash.lottie layer count", 11, composition.layers.size)

        // 9:16 at half resolution: the asset's native aspect, so Fit placement
        // is exact and a cropped/letterboxed regression cannot hide here.
        listOf(0f, 48f, 96f, 136f, 191f).forEach { frame ->
            val stats = render(composition, frame)
            Log.i(
                "SplashLottieRenderTest",
                "frame=$frame foreground=" + stats.foreground +
                    " central=" + stats.centralForeground +
                    " y=" + stats.centralMinY + "-" + stats.centralMaxY,
            )
            if (frame == 0f) {
                // The first frame is the designed dark backdrop, not a flash.
                assertEquals("frame 0 must stay fully opaque", stats.width * stats.height, stats.background)
                assertEquals("frame 0 should not draw the character yet", 0, stats.foreground)
            } else {
                assertTrue(
                    "frame $frame drew no character pixels",
                    stats.centralForeground > 50_000,
                )
                assertTrue(
                    "frame $frame character is outside the visible safe area",
                    stats.centralMinY in 200..340 && stats.centralMaxY in 680..820,
                )
            }
        }
    }

    private fun render(composition: LottieComposition, frame: Float): RenderStats {
        val width = 540
        val height = 960
        val drawable = LottieDrawable().apply {
            this.composition = composition
            setBounds(0, 0, width, height)
            progress = frame / 192f
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        bitmap.eraseColor(Color.TRANSPARENT)
        drawable.draw(canvas)

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val background = pixels[0]
        var opaque = 0
        var foreground = 0
        var centralForeground = 0
        var centralMinY = height
        var centralMaxY = -1
        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = pixels[y * width + x]
                if (Color.alpha(pixel) == 255) opaque++
                if (Color.alpha(pixel) <= 8) continue
                val delta = kotlin.math.abs(Color.red(pixel) - Color.red(background)) +
                    kotlin.math.abs(Color.green(pixel) - Color.green(background)) +
                    kotlin.math.abs(Color.blue(pixel) - Color.blue(background))
                if (delta <= 18) continue
                foreground++
                if (x in 90 until 450 && y in 200 until 820) {
                    centralForeground++
                    if (centralMinY > y) centralMinY = y
                    if (centralMaxY < y) centralMaxY = y
                }
            }
        }
        bitmap.recycle()
        return RenderStats(
            width = width,
            height = height,
            background = opaque,
            foreground = foreground,
            centralForeground = centralForeground,
            centralMinY = centralMinY,
            centralMaxY = centralMaxY,
        )
    }
}
