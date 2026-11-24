package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.KsvgDiagramRenderer
import com.penguiniq.ai.ui.markdown.SvgQuality
import com.penguiniq.ai.ui.markdown.SvgSanitizer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Phase P0 — subject diagram fixtures.
 *
 * These are the four shapes the product actually promises: a Physics circuit, a
 * Chemistry structure, a Mathematics graph and a Biology anatomy figure. Each
 * one must pass the sanitiser, survive quality polish byte-identically, and be
 * accepted by KSVG. If KSVG ever drops one of these constructs (dashed strokes,
 * marker arrowheads, `<tspan>` offsets, leader lines), this test fails before a
 * student ever sees a blank card.
 *
 * Fixtures also double as documentation of what "good" looks like for the four
 * subjects — see `docs/svg-diagram-spec.md`.
 */
class DiagramSubjectFixturesTest {

    private val physicsCircuit = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 420 240">
          <title>Series circuit</title>
          <desc>A battery, two resistors and an ammeter in a single loop.</desc>
          <defs>
            <marker id="ar" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="6" markerHeight="6" orient="auto">
              <path d="M0,0 L10,5 L0,10 z" fill="#1F2A37" />
            </marker>
          </defs>
          <rect x="10" y="10" width="400" height="220" rx="10" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2" />
          <line x1="60" y1="60" x2="360" y2="60" stroke="#1F2A37" stroke-width="2" />
          <line x1="60" y1="60" x2="60" y2="170" stroke="#1F2A37" stroke-width="2" />
          <line x1="360" y1="60" x2="360" y2="170" stroke="#1F2A37" stroke-width="2" />
          <line x1="60" y1="170" x2="360" y2="170" stroke="#1F2A37" stroke-width="2" />
          <rect x="150" y="50" width="60" height="20" fill="#E8F1FF" stroke="#1F2A37" stroke-width="2" />
          <rect x="250" y="50" width="60" height="20" fill="#E8F1FF" stroke="#1F2A37" stroke-width="2" />
          <text x="152" y="44" font-family="sans-serif" font-size="13" fill="#1F2A37">R1</text>
          <text x="252" y="44" font-family="sans-serif" font-size="13" fill="#1F2A37">R2</text>
          <line x1="40" y1="105" x2="40" y2="125" stroke="#1F2A37" stroke-width="2" />
          <line x1="52" y1="110" x2="52" y2="120" stroke="#1F2A37" stroke-width="2" />
          <text x="14" y="146" font-family="sans-serif" font-size="13" fill="#1F2A37">Battery</text>
          <circle cx="210" cy="170" r="16" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2" />
          <text x="205" y="175" font-family="sans-serif" font-size="12" fill="#1F2A37">A</text>
          <line x1="240" y1="130" x2="240" y2="150" stroke="#2563EB" stroke-width="2" stroke-dasharray="5 4" marker-end="url(#ar)" />
          <text x="250" y="140" font-family="sans-serif" font-size="12" fill="#2563EB">I</text>
        </svg>
    """.trimIndent()

    private val chemistryStructure = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 360 300">
          <title>Benzene ring with substituent</title>
          <desc>A hexagon with three alternate double bonds and a hydroxyl group.</desc>
          <rect x="8" y="8" width="344" height="284" rx="10" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2" />
          <polygon points="180,60 260,105 260,195 180,240 100,195 100,105" fill="#E8F1FF" stroke="#1F2A37" stroke-width="2" />
          <polygon points="180,80 243,116 243,184 180,220 117,184 117,116" fill="none" stroke="#1F2A37" stroke-width="1.5" />
          <line x1="150" y1="95" x2="150" y2="145" stroke="#1F2A37" stroke-width="2" />
          <line x1="210" y1="95" x2="210" y2="145" stroke="#1F2A37" stroke-width="2" />
          <line x1="180" y1="200" x2="180" y2="240" stroke="#1F2A37" stroke-width="2" />
          <line x1="180" y1="60" x2="180" y2="24" stroke="#1F2A37" stroke-width="2" />
          <text x="188" y="20" font-family="sans-serif" font-size="14" fill="#1F2A37">OH</text>
          <text x="96" y="266" font-family="sans-serif" font-size="13" fill="#6B7280">C6H5OH</text>
          <text x="286" y="120" font-family="sans-serif" font-size="11" fill="#2563EB"><tspan x="286" dy="0">pi</tspan><tspan x="286" dy="14">cloud</tspan></text>
        </svg>
    """.trimIndent()

    private val mathsGraph = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 300">
          <title>Parabola</title>
          <desc>Graph of y equals x squared with the vertex at the origin.</desc>
          <defs>
            <marker id="ax" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="6" markerHeight="6" orient="auto">
              <path d="M0,0 L10,5 L0,10 z" fill="#1F2A37" />
            </marker>
          </defs>
          <rect x="8" y="8" width="384" height="284" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2" />
          <line x1="50" y1="240" x2="360" y2="240" stroke="#1F2A37" stroke-width="2" marker-end="url(#ax)" />
          <line x1="80" y1="270" x2="80" y2="40" stroke="#1F2A37" stroke-width="2" marker-end="url(#ax)" />
          <path d="M40 60 Q 80 240 120 240 Q 200 240 280 60" fill="none" stroke="#2563EB" stroke-width="2.5" />
          <line x1="80" y1="240" x2="200" y2="240" stroke="#6B7280" stroke-width="1.5" stroke-dasharray="4 4" />
          <line x1="200" y1="240" x2="200" y2="145" stroke="#6B7280" stroke-width="1.5" stroke-dasharray="4 4" />
          <circle cx="200" cy="145" r="4" fill="#2563EB" />
          <text x="360" y="262" font-family="sans-serif" font-size="13" fill="#1F2A37">x</text>
          <text x="60" y="40" font-family="sans-serif" font-size="13" fill="#1F2A37">y</text>
          <text x="206" y="136" font-family="sans-serif" font-size="12" fill="#2563EB">(1, 1)</text>
          <text x="24" y="228" font-family="sans-serif" font-size="12" fill="#1F2A37">O</text>
        </svg>
    """.trimIndent()

    private val biologyCell = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 420 320">
          <title>Plant cell</title>
          <desc>A rectangular plant cell with a cell wall, nucleus, vacuole and chloroplasts.</desc>
          <rect x="10" y="10" width="400" height="300" rx="14" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2" />
          <rect x="26" y="26" width="368" height="268" rx="10" fill="#E8F1FF" stroke="#1F2A37" stroke-width="2" />
          <circle cx="150" cy="130" r="40" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2" />
          <circle cx="150" cy="130" r="14" fill="#2563EB" opacity="0.35" />
          <ellipse cx="290" cy="150" rx="70" ry="52" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2" stroke-dasharray="7 5" />
          <ellipse cx="110" cy="240" rx="26" ry="14" fill="#0EA5E9" opacity="0.45" stroke="#1F2A37" stroke-width="1.5" />
          <ellipse cx="190" cy="250" rx="26" ry="14" fill="#0EA5E9" opacity="0.45" stroke="#1F2A37" stroke-width="1.5" />
          <line x1="150" y1="130" x2="150" y2="60" stroke="#6B7280" stroke-width="1.5" />
          <text x="156" y="56" font-family="sans-serif" font-size="13" fill="#1F2A37">Nucleus</text>
          <line x1="290" y1="150" x2="330" y2="90" stroke="#6B7280" stroke-width="1.5" />
          <text x="290" y="80" font-family="sans-serif" font-size="13" fill="#1F2A37">Vacuole</text>
          <line x1="110" y1="254" x2="90" y2="286" stroke="#6B7280" stroke-width="1.5" />
          <text x="40" y="300" font-family="sans-serif" font-size="12" fill="#1F2A37">Chloroplast</text>
          <text x="26" y="20" font-family="sans-serif" font-size="12" fill="#6B7280">Cell wall</text>
        </svg>
    """.trimIndent()

    private val fixtures = mapOf(
        "physics/circuit" to physicsCircuit,
        "chemistry/structure" to chemistryStructure,
        "maths/graph" to mathsGraph,
        "biology/cell" to biologyCell,
    )

    @Test
    fun every_subject_fixture_is_valid_polish_stable_and_parseable() {
        for ((name, svg) in fixtures) {
            assertNull("$name: sanitizer rejected", SvgSanitizer.check(svg))

            val polished = SvgQuality.polish(svg)
            assertFalse("$name: polish changed a clean document", polished.changed)
            assertEquals("$name: polish rewrote a clean document", svg, polished.svg)

            val parsed = runBlocking { KsvgDiagramRenderer.parse(svg) }
            assertNotNull("$name: KSVG failed to parse", parsed)
            val ratio = parsed!!.aspectRatio
            assertTrue("$name: implausible aspect ratio $ratio", ratio in 0.5f..2.5f)
        }
    }

    @Test
    fun fixtures_use_the_contract_palette_and_accessible_title() {
        for ((name, svg) in fixtures) {
            val colours = Regex("#[0-9A-Fa-f]{6}").findAll(svg)
                .map { it.value.uppercase() }
                .filter { it != "#000000" }
                .toSet()
            val allowed = setOf("#1F2A37", "#2563EB", "#0EA5E9", "#6B7280", "#FFFFFF", "#E8F1FF")
            assertTrue("$name: off-palette colours ${colours - allowed}", colours.all { it in allowed })
            assertTrue("$name: missing <title>", svg.contains("<title>"))
            assertTrue("$name: missing <desc>", svg.contains("<desc>"))
        }
    }

    @Test
    fun physics_fixture_has_arrowhead_dashes_and_labels() {
        val svg = fixtures.getValue("physics/circuit")
        assertTrue("marker arrowhead missing", svg.contains("marker-end=\"url(#ar)\""))
        assertTrue("dashed construction/current line missing", svg.contains("stroke-dasharray"))
        assertTrue("unit/label missing", svg.contains(">I<") || svg.contains(">A<"))
        assertTrue(abs(aspectRatio(svg) - 420f / 240f) < 0.01f)
    }

    @Test
    fun maths_fixture_marks_the_axis_arrowheads_and_origin() {
        val svg = fixtures.getValue("maths/graph")
        assertEquals(2, Regex("marker-end=\"url\\(#ax\\)\"").findAll(svg).count())
        assertTrue("origin label missing", svg.contains(">O<"))
    }

    private fun aspectRatio(svg: String): Float {
        val box = Regex("viewBox=\"0 0 ([0-9.]+) ([0-9.]+)\"").find(svg)!!
        val w = box.groupValues[1].toFloat()
        val h = box.groupValues[2].toFloat()
        return w / h
    }
}
