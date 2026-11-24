package com.penguiniq.ai.ui.markdown

import android.graphics.Canvas
import com.penguiniq.ai.net.DiagnosticLog
import hu.oandras.ksvg.SVG
import hu.oandras.ksvg.logger.LoggerContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

/*
 * Phase SVG-M2 — parsing and drawing for AI-generated diagrams.
 *
 * Why an interface: KSVG is a pinned beta (1.0.0-beta03). Keeping parse/draw
 * behind this seam means a future renderer swap (or a version bump with a
 * changed API) touches one implementation instead of the UI and the tests.
 *
 * Threading: parsing is CPU work on a several-KB XML document, so it runs on
 * Dispatchers.Default with a hard timeout. Drawing happens on the Compose
 * canvas directly — no Bitmap, no intermediate Drawable, no allocation per
 * frame. That is also why diagrams stay crisp at any density and in the
 * fullscreen viewer.
 */

/** A parsed document plus the aspect ratio the UI needs to size its box. */
data class ParsedDiagram(
    val svg: SVG,
    /** width/height from the document (or 16:9 when the document has none). */
    val aspectRatio: Float,
)

interface DiagramRenderer {
    /** Returns null when the document cannot be parsed (never throws). */
    suspend fun parse(svg: String): ParsedDiagram?

    /** Draws [parsed] into the full bounds of [canvas]. */
    fun draw(parsed: ParsedDiagram, canvas: Canvas)
}

/**
 * KSVG-backed renderer.
 *
 * Safety: parsing always uses `isInternalEntitiesEnabled = false` (no entity
 * expansion / billion-laughs), no [hu.oandras.ksvg.ExternalFileResolver] (no file
 * or network access), and animation parsing disabled. The sanitizer runs again
 * here as defence in depth, so a caller that forgets to sanitise cannot reach
 * the parser with a hostile document.
 */
object KsvgDiagramRenderer : DiagramRenderer {

    private const val PARSE_TIMEOUT_MS = 1_200L
    // 24 covers a full study session's scroll-back (2 diagrams per answer)
    // without holding more than a few hundred KB of parsed documents.
    private const val MAX_CACHED = 24

    /** No-op logging: nothing from a model-generated document belongs in logcat. */
    private object SilentLogger : LoggerContext {
        override fun log(level: Int, tag: String, message: String) = Unit
        override fun isLoggable(tag: String, level: Int): Boolean = false
    }

    private val cache = object : LinkedHashMap<String, ParsedDiagram>(MAX_CACHED, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ParsedDiagram>?): Boolean =
            size > MAX_CACHED
    }

    /** Test/diagnostic counter: how many documents were actually parsed. */
    val parseCount = AtomicInteger()

    override suspend fun parse(svg: String): ParsedDiagram? {
        if (SvgSanitizer.check(svg) != null) return null
        // Quality polish is idempotent, and applying it here guarantees that even
        // a caller which skipped extraction cannot hand KSVG a document with a
        // label parked at the origin or a NaN coordinate.
        val document = SvgQuality.polishSvg(svg)
        val key = cacheKey(document)
        synchronized(cache) { cache[key] }?.let { return it }

        val parsed = withContext(Dispatchers.Default) {
            try {
                withTimeout(PARSE_TIMEOUT_MS) {
                    val parsedSvg = SVG.getFromString(
                        svg = document,
                        parseAnimations = false,
                        loggerContext = SilentLogger,
                        externalFileResolver = null,
                        isInternalEntitiesEnabled = false,
                    )
                    parseCount.incrementAndGet()
                    ParsedDiagram(parsedSvg, aspectRatioOf(parsedSvg))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Reason enum + size only: the document itself must never be logged.
                DiagnosticLog.log {
                    "[Diagram] parse failed ${e::class.simpleName} len=${document.length} " +
                        "reason=${SvgSanitizer.check(document)}"
                }
                null
            }
        }
        if (parsed != null) synchronized(cache) { cache[key] = parsed }
        return parsed
    }

    override fun draw(parsed: ParsedDiagram, canvas: Canvas) {
        try {
            // The canvas bounds are the viewport; preserveAspectRatio (default
            // xMidYMid meet) letterboxes instead of distorting the drawing.
            parsed.svg.renderToCanvas(canvas)
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            DiagnosticLog.log { "[Diagram] draw failed ${e::class.simpleName}" }
        }
    }

    /** Clears the parse cache (tests / low-memory situations). */
    fun clearCache() {
        synchronized(cache) { cache.clear() }
    }

    private fun aspectRatioOf(document: SVG): Float {
        val w = document.documentWidth
        val h = document.documentHeight
        if (w > 0f && h > 0f) {
            val ratio = w / h
            if (ratio.isFinite() && ratio > 0.05f && ratio < 20f) return ratio
        }
        return 16f / 9f
    }

    private fun cacheKey(svg: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(svg.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (b in digest) append("%02x".format(b))
        }
    }
}
