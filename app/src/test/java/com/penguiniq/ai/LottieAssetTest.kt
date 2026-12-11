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
 * Guards the four Chat/Exercise hero dotLottie assets. Lottie reads these ZIPs directly; a
 * malformed archive or a shape object whose `ty` is not the first key parses
 * without error but can render blank. These tests cover archive shape/key order;
 * the on-device render tests prove actual pixels.
 */
class LottieAssetTest {

    private data class AssetSpec(
        val file: File,
        val layerCount: Int,
        val requiredLayers: List<String>,
    )

    private val specs = listOf(
        AssetSpec(
            file = File("src/main/assets/chat-answer-no-subject.lottie"),
            layerCount = 21,
            requiredLayers = listOf("penguin-nobg", "pencil", "book_page_flip", "desk_top"),
        ),
        AssetSpec(
            file = File("src/main/assets/chat-answer-subject-selected.lottie"),
            layerCount = 14,
            requiredLayers = listOf("penguin-nobg", "pencil", "sharpener_body", "book", "desk"),
        ),
        AssetSpec(
            file = File("src/main/assets/exercise-no-subject.lottie"),
            layerCount = 18,
            requiredLayers = listOf("penguin-nobg", "clipboard", "pencil", "whistle", "desk"),
        ),
        AssetSpec(
            file = File("src/main/assets/exercise-subject-selected.lottie"),
            layerCount = 26,
            requiredLayers = listOf("penguin-nobg", "library_ladder", "shelf_books", "chapter_tab", "falling_book"),
        ),
    )

    @Test
    fun lottie_assets_are_valid_dotlottie_archives() {
        specs.forEach { spec ->
            assertTrue("${spec.file.name} is missing", spec.file.isFile)
            ZipFile(spec.file).use { zip ->
                assertTrue("${spec.file.name}: manifest.json is missing", zip.getEntry("manifest.json") != null)
                assertTrue("${spec.file.name}: animation.json is missing", zip.getEntry("a/animation.json") != null)

                // Lottie 6.6 parses EVERY non-manifest .json entry and keeps
                // the last one. A dotLottie state machine (s/*.json) therefore
                // replaces the real composition with an empty one and renders
                // a blank box.
                val animationEntries = zip.entries().asSequence()
                    .filter { it.name.endsWith(".json") && it.name != "manifest.json" }
                    .toList()
                assertEquals(
                    "${spec.file.name}: expected exactly one Lottie composition entry, found $animationEntries",
                    1,
                    animationEntries.size,
                )
                assertEquals("a/animation.json", animationEntries.single().name)
            }
        }
    }

    @Test
    fun lottie_assets_contain_their_full_scene() {
        specs.forEach { spec ->
            val json = readAnimation(spec.file)
            val root = Json.parseToJsonElement(json).jsonObject

            assertEquals("${spec.file.name}: width", 500, root.getValue("w").jsonPrimitive.content.toInt())
            assertEquals("${spec.file.name}: height", 500, root.getValue("h").jsonPrimitive.content.toInt())
            assertEquals(
                "${spec.file.name}: layer count",
                spec.layerCount,
                root.getValue("layers").jsonArray.size,
            )
            val duration = root.getValue("op").jsonPrimitive.content.toFloat() -
                root.getValue("ip").jsonPrimitive.content.toFloat()
            assertEquals("${spec.file.name}: timeline", 144f, duration, 0.01f)

            spec.requiredLayers.forEach { layer ->
                assertTrue(
                    "${spec.file.name}: expected the $layer layer",
                    json.contains("\"$layer\""),
                )
            }
        }
    }

    @Test
    fun shape_content_starts_with_ty_for_lottie_parser() {
        specs.forEach { spec ->
            val root = Json.parseToJsonElement(readAnimation(spec.file)).jsonObject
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
                        assertShapeContentOrder("${spec.file.name}:$layerName", shapes)
                    }
                }
            }
        }
    }

    private fun readAnimation(file: File): String =
        ZipFile(file).use { zip ->
            zip.getInputStream(zip.getEntry("a/animation.json"))
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        }

    /**
     * Lottie 6.6 ContentModelParser stops reading as soon as it sees `ty` and
     * treats everything before it as unknown. A shape exported with `it` (or any
     * other property) before `ty` therefore loses its contents and renders
     * nothing, even though the composition itself parses. Keep `ty` first.
     */
    private fun assertShapeContentOrder(owner: String, shapes: JsonArray) {
        shapes.forEach { element ->
            val shape = element.jsonObject
            assertTrue(
                "$owner: every shape content object must contain ty",
                "ty" in shape,
            )
            assertEquals(
                "$owner: Lottie requires ty to be the first key of a shape content object",
                "ty",
                shape.keys.first(),
            )
            shape["it"]?.jsonArray?.forEach { childElement ->
                val child = childElement.jsonObject
                assertTrue(
                    "$owner: every nested shape content object must contain ty",
                    "ty" in child,
                )
                assertEquals(
                    "$owner: Lottie requires ty to be the first key of a nested shape content object",
                    "ty",
                    child.keys.first(),
                )
                child["it"]?.let { nested -> assertShapeContentOrder(owner, nested.jsonArray) }
            }
        }
    }
}