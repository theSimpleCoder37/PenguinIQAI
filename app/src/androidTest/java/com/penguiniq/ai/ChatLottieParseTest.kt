package com.penguiniq.ai

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.airbnb.lottie.LottieCompositionFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device guard for dotLottie archive/state-machine handling, not a visibility test.
 *
 * Lottie 6.6 parses a state-machine JSON entry as another composition and can
 * replace the real animation with an empty 0 x 0 result. These tests use the
 * same asset loader as the screen and check bounds/layer count/timeline. They
 * cannot catch empty shape content; ChatLottieRenderTest and the JVM key-order
 * test cover that separate failure mode.
 */
@RunWith(AndroidJUnit4::class)
class ChatLottieParseTest {

    @Test
    fun no_subject_dotlottie_parses_the_full_desk_scene() {
        assertChatAsset(asset = "chat-answer-no-subject.lottie", expectedLayers = 21)
    }

    @Test
    fun subject_selected_dotlottie_parses_the_full_desk_scene() {
        assertChatAsset(asset = "chat-answer-subject-selected.lottie", expectedLayers = 14)
    }

    private fun assertChatAsset(asset: String, expectedLayers: Int) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val composition = LottieCompositionFactory
            .fromAssetSync(context, asset)
            .value

        assertNotNull("$asset did not parse", composition)
        composition ?: return
        // Lottie scales the parsed bounds by display density, so assert the
        // 1:1 art ratio and the timeline rather than a raw pixel size.
        assertEquals(composition.bounds.width(), composition.bounds.height())
        assertEquals(expectedLayers, composition.layers.size)
        assertEquals(144f, composition.endFrame - composition.startFrame, 0.01f)
    }
}
