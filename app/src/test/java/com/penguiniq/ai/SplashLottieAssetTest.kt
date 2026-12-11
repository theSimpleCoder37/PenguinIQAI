package com.penguiniq.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

/**
 * UI-13: the splash is a full-bleed 1080x1920 dotLottie, unlike the four
 * square hero assets. It still follows the same packaging rules: exactly one
 * composition entry, no state machine, and every shape object starts with ty.
 */
class SplashLottieAssetTest {

    private val asset = File("src/main/assets/splash.lottie")

    @Test
    fun splash_is_a_single_composition_dotlottie() {
        assertTrue("splash.lottie is missing", asset.isFile)
        assertTrue("splash.lottie should stay under 100 KB", asset.length() < 100_000)
        ZipFile(asset).use { zip ->
            assertTrue("manifest.json is missing", zip.getEntry("manifest.json") != null)
            assertTrue("a/animation.json is missing", zip.getEntry("a/animation.json") != null)
            val entries = zip.entries().asSequence()
                .filter { it.name.endsWith(".json") && it.name != "manifest.json" }
                .toList()
            assertEquals("exactly one composition entry expected", 1, entries.size)
            assertEquals("a/animation.json", entries.single().name)
        }
    }

    @Test
    fun splash_keeps_the_artist_timeline_and_scene_layers() {
        val root = Json.parseToJsonElement(readAnimation()).jsonObject
        assertEquals("width", 1080, root.getValue("w").jsonPrimitive.content.toInt())
        assertEquals("height", 1920, root.getValue("h").jsonPrimitive.content.toInt())
        assertEquals("frame rate", 60f, root.getValue("fr").jsonPrimitive.content.toFloat(), 0.01f)
        assertEquals("layer count", 11, root.getValue("layers").jsonArray.size)

        val duration = root.getValue("op").jsonPrimitive.content.toFloat() -
            root.getValue("ip").jsonPrimitive.content.toFloat()
        assertEquals("timeline", 192f, duration, 0.01f)

        val names = root.getValue("layers").jsonArray.map {
            it.jsonObject.getValue("nm").jsonPrimitive.content
        }
        listOf(
            "__bg_color",
            "bg_glow",
            "ground_shadow",
            "penguin-nobg",
            "discovery_sparkle",
        ).forEach { expected ->
            assertTrue("missing $expected layer", expected in names)
        }
    }

    @Test
    fun splash_shape_content_starts_with_ty() {
        val root = Json.parseToJsonElement(readAnimation()).jsonObject
        val layerArrays = mutableListOf<JsonArray>()
        root["layers"]?.jsonArray?.let(layerArrays::add)
        root["assets"]?.jsonArray?.forEach { asset ->
            (asset as? JsonObject)?.get("layers")?.let { layerArrays.add(it.jsonArray) }
        }
        layerArrays.forEach { layers ->
            layers.forEach { layerElement ->
                val layer = layerElement.jsonObject
                val layerName = layer["nm"]?.jsonPrimitive?.content ?: "unknown"
                layer["shapes"]?.jsonArray?.let { shapes ->
                    assertShapeContentOrder("splash.lottie:$layerName", shapes)
                }
            }
        }
    }

    private fun readAnimation(): String =
        ZipFile(asset).use { zip ->
            zip.getInputStream(zip.getEntry("a/animation.json"))
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        }

    private fun assertShapeContentOrder(owner: String, shapes: JsonArray) {
        shapes.forEach { element ->
            val shape = element.jsonObject
            assertTrue("$owner: every shape object needs ty", "ty" in shape)
            assertEquals(
                "$owner: Lottie requires ty as the first key",
                "ty",
                shape.keys.first(),
            )
            shape["it"]?.jsonArray?.forEach { childElement ->
                val child = childElement.jsonObject
                assertTrue("$owner: nested shape needs ty", "ty" in child)
                assertEquals(
                    "$owner: nested shape requires ty first",
                    "ty",
                    child.keys.first(),
                )
                child["it"]?.let { nested -> assertShapeContentOrder(owner, nested.jsonArray) }
            }
        }
    }
}
