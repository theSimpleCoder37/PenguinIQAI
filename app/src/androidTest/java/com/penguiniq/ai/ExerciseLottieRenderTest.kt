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
 * Pixel-level guard for the Exercise no-subject and subject-selected heroes.
 *
 * Both compositions parse even when every shape group is empty, so layer
 * counts and bounds cannot catch the "only the glow is visible" bug. This
 * rasterises the real assets and checks total coverage plus the character
 * region. The desk/shelf occupies the edges, so the crop stays on the penguin.
 */
@RunWith(AndroidJUnit4::class)
class ExerciseLottieRenderTest {

    private data class AssetSpec(
        val asset: String,
        val layerCount: Int,
        val characterLeft: Int,
        val characterTop: Int,
        val characterRight: Int,
        val characterBottom: Int,
    )

    private val specs = listOf(
        AssetSpec(
            asset = "exercise-no-subject.lottie",
            layerCount = 18,
            characterLeft = 100,
            characterTop = 140,
            characterRight = 300,
            characterBottom = 490,
        ),
        AssetSpec(
            asset = "exercise-subject-selected.lottie",
            layerCount = 26,
            characterLeft = 100,
            characterTop = 80,
            characterRight = 380,
            characterBottom = 490,
        ),
    )

    private data class RenderStats(
        val visiblePixels: Int,
        val characterPixels: Int,
        val minX: Int,
        val minY: Int,
        val maxX: Int,
        val maxY: Int,
    )

    @Test
    fun exercise_heroes_draw_the_character_not_only_the_glow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        specs.forEach { spec ->
            val composition = LottieCompositionFactory.fromAssetSync(context, spec.asset).value
            requireNotNull(composition) { spec.asset + " did not parse" }
            assertEquals(spec.asset + " layer count", spec.layerCount, composition.layers.size)

            listOf(0f, 30f, 60f, 120f).forEach { frame ->
                val stats = render(composition, frame, spec)
                val label = spec.asset + " frame=" + frame
                Log.i(
                    "ExerciseLottieRenderTest",
                    label + " visible=" + stats.visiblePixels +
                        " character=" + stats.characterPixels +
                        " bbox=" + stats.minX + "," + stats.minY + "-" +
                        stats.maxX + "," + stats.maxY,
                )
                assertTrue(
                    label + " drew only " + stats.visiblePixels + " visible pixels",
                    stats.visiblePixels > 20_000,
                )
                if (frame == 30f) {
                    assertTrue(
                        label + " character area drew only " + stats.characterPixels + " pixels",
                        stats.characterPixels > 20_000,
                    )
                }
            }
        }
    }

    private fun render(
        composition: LottieComposition,
        frame: Float,
        spec: AssetSpec,
    ): RenderStats {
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
                // Penguin body/face, excluding the desk/shelf edges.
                if (x in spec.characterLeft until spec.characterRight &&
                    y in spec.characterTop until spec.characterBottom
                ) {
                    character++
                }
            }
        }
        bitmap.recycle()
        return RenderStats(visible, character, minX, minY, maxX, maxY)
    }
}
