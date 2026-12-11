package com.penguiniq.ai

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

/**
 * Guards the Home hero asset itself. Lottie loads a dotLottie ZIP from
 * `assets/home.lottie`; a malformed archive would only show the static
 * fallback at runtime, which is hard to notice in a build-only check.
 */
class HomeLottieAssetTest {

    private val asset = File("src/main/assets/home.lottie")

    @Test
    fun home_lottie_is_a_valid_dotlottie_archive() {
        assertTrue("home.lottie is missing", asset.isFile)
        ZipFile(asset).use { zip ->
            assertTrue("manifest.json is missing", zip.getEntry("manifest.json") != null)
            assertTrue("animation.json is missing", zip.getEntry("a/animation.json") != null)
        }
    }

    @Test
    fun home_lottie_contains_the_keykeeper_composition() {
        val json = ZipFile(asset).use { zip ->
            zip.getInputStream(zip.getEntry("a/animation.json"))
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        }

        assertTrue("expected the penguin layer", json.contains("\"penguin-nobg\""))
        assertTrue("expected the brass key", json.contains("\"brass_key\""))
        assertTrue("expected the book stack", json.contains("\"book_top_cover\""))
    }
}
