package com.penguiniq.ai

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.penguiniq.ai.ui.theme.LottieGlowLight
import com.penguiniq.ai.ui.theme.SnowField
import com.penguiniq.ai.ui.theme.chatHeroSizeDp
import com.penguiniq.ai.ui.theme.exerciseHeroSizeDp
import com.penguiniq.ai.ui.theme.homeMascotSizeDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * Locks the responsive hero rules and the light-theme halo legibility. Home and
 * Chat previously used fixed caps (280 dp / 380 dp), which made small phones
 * cramped and left tablets with a tiny character. Exercise adds a body-height
 * reserve and floor because its empty state lives inside a scrolling column. The original
 * light glow was also only ~12/255 away from SnowField, so it looked absent.
 * These are pure JVM calculations, so a future size/color regression fails fast.
 */
class LottieHeroSizingTest {

    @Test
    fun home_hero_grows_from_small_phone_to_tablet_without_exceeding_width() {
        assertEquals(195.84f, homeMascotSizeDp(272f), 0.01f) // 320 dp screen, 24 dp side padding
        assertEquals(224.64f, homeMascotSizeDp(312f), 0.01f) // 360 dp screen
        assertEquals(240f, homeMascotSizeDp(364f), 0.01f)    // large phone stays compact
        assertEquals(276f, homeMascotSizeDp(552f), 0.01f)    // small tablet
        assertEquals(320f, homeMascotSizeDp(640f), 0.01f)    // 1000+ dp tablet column cap
        assertEquals(100f, homeMascotSizeDp(100f), 0.01f)    // pathological narrow window
    }

    @Test
    fun chat_hero_is_smaller_on_phones_but_larger_on_tablets() {
        assertEquals(230.4f, chatHeroSizeDp(320f, 600f), 0.01f)
        assertEquals(259.2f, chatHeroSizeDp(360f, 600f), 0.01f)
        assertEquals(280f, chatHeroSizeDp(412f, 600f), 0.01f)
        assertEquals(320f, chatHeroSizeDp(640f, 600f), 0.01f)
        assertEquals(360f, chatHeroSizeDp(800f, 600f), 0.01f)
        assertEquals(360f, chatHeroSizeDp(1000f, 600f), 0.01f)
    }

    @Test
    fun chat_hero_yields_to_short_height_so_copy_never_overlaps() {
        assertEquals(220f, chatHeroSizeDp(360f, 220f), 0.01f)
        assertEquals(180f, chatHeroSizeDp(180f, 600f), 0.01f)
    }

    @Test
    fun exercise_hero_reserves_copy_space_and_stays_scroll_safe() {
        // Body height is measured after the top bar and the intro copy. The
        // 104 dp reserve is for the stage gap + caption + body copy; the 120 dp
        // floor keeps the art readable when the body is shorter than that.
        assertEquals(259.2f, exerciseHeroSizeDp(360f, 600f), 0.01f)
        assertEquals(120f, exerciseHeroSizeDp(360f, 216f), 0.01f)
        assertEquals(120f, exerciseHeroSizeDp(360f, 80f), 0.01f)
        assertEquals(230.4f, exerciseHeroSizeDp(320f, 600f), 0.01f)
        assertEquals(156f, exerciseHeroSizeDp(320f, 260f), 0.01f)
        assertEquals(80f, exerciseHeroSizeDp(80f, 600f), 0.01f)
    }

    @Test
    fun light_glow_has_visible_separation_from_snowfield() {
        // Center of the radial gradient (behind the character).
        val center = LottieGlowLight.compositeOver(SnowField)
        assertTrue(
            "light glow center is too close to SnowField: $center",
            colorDistance(center, SnowField) > 0.12f,
        )
        // Current gradient keeps 65% of the glow alpha at its 60% stop; that is
        // the part of the ring the character does not cover.
        val visibleRing = LottieGlowLight
            .copy(alpha = LottieGlowLight.alpha * 0.65f)
            .compositeOver(SnowField)
        assertTrue(
            "light glow ring is too faint: $visibleRing",
            colorDistance(visibleRing, SnowField) > 0.08f,
        )
    }

    private fun colorDistance(a: Color, b: Color): Float {
        val dr = a.red - b.red
        val dg = a.green - b.green
        val db = a.blue - b.blue
        return sqrt(dr * dr + dg * dg + db * db)
    }
}
