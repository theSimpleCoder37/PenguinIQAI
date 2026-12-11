package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.KsvgDiagramRenderer
import com.penguiniq.ai.ui.markdown.SvgRejectReason
import com.penguiniq.ai.ui.markdown.SvgSanitizer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/*
 * Phase SVG-M2 — KSVG parse layer on the JVM.
 *
 * KSVG's parser/colour code is pure Kotlin (its XmlPullParser is in-library), so
 * these run without Robolectric or a device. Rendering pixels is covered by the
 * instrumented test instead.
 */
class SvgParseTest {

    private val simple = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 180">
          <title>Simple</title>
          <desc>Rectangle with a label</desc>
          <rect x="10" y="10" width="120" height="60" fill="#E8F1FF" stroke="#1F2A37"/>
          <text x="20" y="100" font-family="sans-serif" font-size="14" fill="#1F2A37">A</text>
        </svg>
    """.trimIndent()

    @Test
    fun `parses a simple document and reports its aspect ratio`() = runBlocking {
        KsvgDiagramRenderer.clearCache()
        val parsed = KsvgDiagramRenderer.parse(simple)
        assertNotNull(parsed)
        assertTrue(abs(parsed!!.aspectRatio - (320f / 180f)) < 0.01f)
    }

    @Test
    fun `parses path, gradient and marker`() = runBlocking {
        val svg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 240">
              <defs>
                <linearGradient id="g1" x1="0" y1="0" x2="1" y2="0">
                  <stop offset="0" stop-color="#2563EB"/>
                  <stop offset="1" stop-color="#0EA5E9"/>
                </linearGradient>
                <marker id="arrow" markerWidth="8" markerHeight="8" refX="6" refY="3" orient="auto">
                  <path d="M0 0 L6 3 L0 6 Z" fill="#1F2A37"/>
                </marker>
              </defs>
              <path d="M20 120 C 120 20, 280 220, 380 120" fill="none" stroke="url(#g1)" stroke-width="3"/>
              <line x1="20" y1="200" x2="380" y2="200" stroke="#1F2A37" marker-end="url(#arrow)"/>
              <circle cx="200" cy="120" r="24" fill="#fff" stroke="#2563EB"/>
            </svg>
        """.trimIndent()
        assertNotNull(KsvgDiagramRenderer.parse(svg))
    }

    @Test
    fun `parses a dense realistic diagram with every allowed feature`() = runBlocking {
        // Mirrors what the prompt asks for at the edge of its budget: layered
        // groups, clipPath, reuse via <use>, radial gradient, rotated labels and
        // multi-line tspan. If any of these break, answers silently lose diagrams.
        val svg = buildString {
            append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 520 320">""")
            append("""<title>Photosynthesis</title><desc>Light energy drives sugar formation in the chloroplast.</desc>""")
            append("""<defs>""")
            append("""<radialGradient id="sun"><stop offset="0" stop-color="#0EA5E9"/><stop offset="1" stop-color="#E8F1FF"/></radialGradient>""")
            append("""<marker id="a" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="6" markerHeight="6" orient="auto"><path d="M0,0 L10,5 L0,10 z" fill="#1F2A37"/></marker>""")
            append("""<clipPath id="clip"><rect x="16" y="16" width="488" height="288" rx="12"/></clipPath>""")
            append("""</defs>""")
            append("""<g clip-path="url(#clip)">""")
            append("""<rect x="16" y="16" width="488" height="288" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2"/>""")
            append("""<circle cx="90" cy="80" r="40" fill="url(#sun)" stroke="#1F2A37" stroke-width="2"/>""")
            append("""<text x="60" y="86" font-family="sans-serif" font-size="14" fill="#1F2A37">Light</text>""")
            append("""<line x1="132" y1="80" x2="188" y2="80" stroke="#1F2A37" stroke-width="2" marker-end="url(#a)"/>""")
            append("""<rect id="leaf" x="192" y="48" width="140" height="64" rx="8" fill="#E8F1FF" stroke="#1F2A37" stroke-width="2"/>""")
            append("""<text x="204" y="76" font-family="sans-serif" font-size="14" fill="#1F2A37">Chloroplast</text>""")
            append("""<text x="204" y="96" font-family="sans-serif" font-size="12" fill="#6B7280"><tspan x="204" dy="0">6CO2</tspan></text>""")
            append("""<use href="#leaf" transform="translate(0 96)"/>""")
            append("""<text x="350" y="270" font-family="sans-serif" font-size="12" fill="#1F2A37" transform="rotate(-90 350 270)">Oxygen</text>""")
            repeat(24) { i ->
                val x = 24 + (i % 12) * 39
                val y = 200 + (i / 12) * 36
                append("""<rect x="$x" y="$y" width="26" height="26" rx="4" fill="#E8F1FF" stroke="#2563EB" stroke-width="1.5"/>""")
                append("""<text x="${x + 4}" y="${y + 18}" font-family="sans-serif" font-size="12" fill="#2563EB">${i + 1}</text>""")
            }
            append("""</g></svg>""")
        }
        assertNull(SvgSanitizer.check(svg))
        val parsed = KsvgDiagramRenderer.parse(svg)
        assertNotNull("dense diagram failed to parse", parsed)
        assertTrue(abs(parsed!!.aspectRatio - (520f / 320f)) < 0.01f)
    }

    @Test
    fun `document over the element cap is rejected before parsing`() = runBlocking {
        val shapes = (0 until 320).joinToString("") { i ->
            """<rect x="${i % 20 * 10}" y="${i / 20 * 10}" width="8" height="8"/>"""
        }
        val svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 400">$shapes</svg>"""
        assertEquals(SvgRejectReason.TOO_MANY_ELEMENTS, SvgSanitizer.check(svg))
        assertNull(KsvgDiagramRenderer.parse(svg))
    }

    @Test
    fun `malformed xml returns null instead of throwing`() = runBlocking {
        val broken = "<svg xmlns=\"http://www.w3.org/2000/svg\"><rect x=\"1\"</svg>"
        assertNull(KsvgDiagramRenderer.parse(broken))
    }

    @Test
    fun `unsafe document never reaches the parser`() = runBlocking {
        val hostile = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
        assertNull(KsvgDiagramRenderer.parse(hostile))
    }

    @Test
    fun `document without viewBox falls back to a sane aspect ratio`() = runBlocking {
        val noSize = "<svg xmlns=\"http://www.w3.org/2000/svg\"><rect x=\"1\" y=\"1\" width=\"10\" height=\"10\"/></svg>"
        val parsed = KsvgDiagramRenderer.parse(noSize)
        assertNotNull(parsed)
        assertTrue(parsed!!.aspectRatio > 0.05f && parsed.aspectRatio < 20f)
    }

    @Test
    fun `cache avoids reparsing identical documents`() = runBlocking {
        KsvgDiagramRenderer.clearCache()
        val before = KsvgDiagramRenderer.parseCount.get()
        KsvgDiagramRenderer.parse(simple)
        KsvgDiagramRenderer.parse(simple)
        val after = KsvgDiagramRenderer.parseCount.get()
        assertEquals("second parse must be a cache hit", before + 1, after)
    }

    @Test
    fun `cached parse reuses one drawable so scene work is not repeated`() = runBlocking {
        KsvgDiagramRenderer.clearCache()
        val first = KsvgDiagramRenderer.parse(simple)
        val second = KsvgDiagramRenderer.parse(simple)
        assertNotNull(first)
        assertNotNull(second)
        // Drawing through SVG.renderToCanvas() rebuilds KSVG's whole render tree
        // on every call. The drawable owns and caches the scene; keeping one per
        // parsed document is what makes scrolling over a diagram cheap.
        assertSame(first!!.drawable, second!!.drawable)
    }

    @Test
    fun `sanitizer rejects before parsing`() = runBlocking {
        val before = KsvgDiagramRenderer.parseCount.get()
        assertNull(KsvgDiagramRenderer.parse("<svg xmlns=\"x\"><image href=\"#a\"/></svg>"))
        assertEquals(before, KsvgDiagramRenderer.parseCount.get())
        assertEquals(
            com.penguiniq.ai.ui.markdown.SvgRejectReason.UNSUPPORTED_TAG,
            SvgSanitizer.check("<svg xmlns=\"x\"><image href=\"#a\"/></svg>"),
        )
    }
}
