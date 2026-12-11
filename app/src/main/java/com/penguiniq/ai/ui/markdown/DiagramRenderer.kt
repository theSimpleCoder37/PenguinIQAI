package com.penguiniq.ai.ui.markdown

import android.graphics.Canvas
import android.graphics.Picture
import com.penguiniq.ai.net.DiagnosticLog
import hu.oandras.ksvg.KSVGDrawable
import hu.oandras.ksvg.SVG
import hu.oandras.ksvg.logger.LoggerContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/*
 * Phase SVG-M2 — parsing and drawing for AI-generated diagrams.
 *
 * Why an interface: KSVG is a pinned beta (1.0.0-beta03). Keeping parse/draw
 * behind this seam means a future renderer swap (or a version bump with a
 * changed API) touches one implementation instead of the UI and the tests.
 *
 * Threading: parsing is CPU work on a several-KB XML document, so it runs on
 * Dispatchers.Default with a hard timeout. Drawing happens on the Compose
 * canvas through one cached [KSVGDrawable] per parsed document. The drawable is
 * still vector (crisp at any density and in the fullscreen viewer), but it owns
 * KSVG's render scene: direct SVG.renderToCanvas() rebuilds that scene on every
 * single call, which made every scroll frame re-parse the diagram's render tree.
 */

/** A parsed document plus the aspect ratio the UI needs to size its box. */
data class ParsedDiagram(
    val svg: SVG,
    /** width/height from the document (or 16:9 when the document has none). */
    val aspectRatio: Float,
    /**
     * Reusable KSVG drawable. Its render scene is built once and then updated
     * in place when only the viewport (card vs. fullscreen) changes. All draws
     * happen on the main thread, one at a time, as the drawable contract requires.
     */
    internal val drawable: KSVGDrawable,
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

    /**
     * First KSVG draw builds the complete render tree and was measured at
     * ~42 ms for a dense diagram on the debug device. Paying that on the first
     * scrolling frame is still a visible hitch, so force the one-time build on
     * Dispatchers.Default before the UI is told the diagram is Ready. The
     * recorded Picture is thrown away; only the drawable's cached scene is kept.
     */
    private const val PREWARM_MAX_PX = 512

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

    override suspend fun parse(svg: String): ParsedDiagram? = withContext(Dispatchers.Default) {
        // Phase SVG-P0: sanitising, polishing and hashing a multi-KB document
        // are CPU work too. They used to run on the caller (main) thread before
        // this dispatcher switch, so a diagram entering the viewport could block
        // a scroll frame for hundreds of milliseconds. Keep the whole pipeline
        // on Default; only the already-cached result crosses back.
        if (SvgSanitizer.check(svg) != null) return@withContext null
        // Quality polish is idempotent, and applying it here guarantees that even
        // a caller which skipped extraction cannot hand KSVG a document with a
        // label parked at the origin or a NaN coordinate.
        val document = SvgQuality.polishSvg(svg)
        val key = cacheKey(document)
        synchronized(cache) { cache[key] }?.let { return@withContext it }

        val parsed = try {
            // The hard timeout covers XML parsing only. Prewarm is a
            // best-effort performance step: a large but valid document must
            // still render, not be rejected just because its scene took longer
            // than the parser budget.
            val parsedSvg = withTimeout(PARSE_TIMEOUT_MS) {
                SVG.getFromString(
                    svg = document,
                    parseAnimations = false,
                    loggerContext = SilentLogger,
                    externalFileResolver = null,
                    isInternalEntitiesEnabled = false,
                )
            }
            parseCount.incrementAndGet()
            // Built here, on Default, so the first visible card does not pay
            // Drawable construction or the one-time render-tree build on the
            // main thread.
            val aspectRatio = aspectRatioOf(parsedSvg)
            val drawable = parsedSvg.toDrawable(null)
            prewarm(drawable, aspectRatio)
            ParsedDiagram(
                svg = parsedSvg,
                aspectRatio = aspectRatio,
                drawable = drawable,
            )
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
        if (parsed != null) synchronized(cache) { cache[key] = parsed }
        parsed
    }

    /**
     * Builds the drawable render scene once, on the background dispatcher.
     *
     * A software [Picture] is only a recording target: after [endRecording] it is
     * discarded, while the scene stays owned by [drawable]. The main thread then
     * only changes the viewport and replays the already-built tree. If recording
     * is unavailable for any reason, drawing still works: the next main-thread
     * draw builds the scene as before, so this is a performance step, never a
     * correctness dependency.
     */
    private fun prewarm(drawable: KSVGDrawable, aspectRatio: Float) {
        try {
            val width: Int
            val height: Int
            if (aspectRatio >= 1f) {
                width = PREWARM_MAX_PX
                height = (width / aspectRatio).roundToInt().coerceIn(1, PREWARM_MAX_PX)
            } else {
                height = PREWARM_MAX_PX
                width = (height * aspectRatio).roundToInt().coerceIn(1, PREWARM_MAX_PX)
            }
            val picture = Picture()
            val canvas = picture.beginRecording(width, height)
            try {
                drawable.setBounds(0, 0, width, height)
                drawable.draw(canvas)
            } finally {
                runCatching { picture.endRecording() }
            }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Reason class only; never log document content.
            DiagnosticLog.log { "[Diagram] prewarm skipped " + e::class.simpleName }
        }
    }

    override fun draw(parsed: ParsedDiagram, canvas: Canvas) {
        try {
            // The canvas bounds are the viewport; preserveAspectRatio (default
            // xMidYMid meet) letterboxes instead of distorting the drawing.
            // Use the drawable, not svg.renderToCanvas(): the latter has no
            // scene ownership and rebuilds the complete render tree every time
            // it is called (i.e. on every scrolling frame). The drawable keeps
            // the scene and only updates the viewport in place.
            parsed.drawable.setBounds(0, 0, canvas.width, canvas.height)
            parsed.drawable.draw(canvas)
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
