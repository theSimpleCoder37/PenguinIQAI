package com.penguiniq.ai.ui.markdown

/*
 * P0 streaming render model.
 *
 * Settled blocks are frozen; only the live tail is re-processed. This file
 * replaces the old whole-document build that ran SVG extraction, math
 * normalisation, and emphasis repair on every render sample.
 */

private data class ProcessedSegment(
    val blocks: List<RenderBlock>,
    val nextOrdinal: Int,
)

internal fun buildRenderBlocks(text: String, streaming: Boolean): List<RenderBlock> {
    val segments: List<Pair<String, Boolean>> = if (streaming) {
        val (settled, active) = splitForStreaming(text)
        buildList(settled.size + 1) {
            settled.forEach { add(it to false) }
            if (active.isNotEmpty()) add(active to true)
        }
    } else {
        settledRenderBlocks(text).map { it to false }
    }

    val out = ArrayList<RenderBlock>(segments.size)
    var ordinal = 0
    for ((segment, isLive) in segments) {
        val processed = processSegment(segment, isLive, ordinal, streaming)
        ordinal = processed.nextOrdinal
        out += processed.blocks
    }
    return out
}

private fun processSegment(
    segment: String,
    live: Boolean,
    startOrdinal: Int,
    repairDangling: Boolean,
): ProcessedSegment {
    val extraction = extractSvgBlocks(segment, streaming = live, startOrdinal = startOrdinal)
    val blocks = ArrayList<RenderBlock>(extraction.blocks.size)
    for (block in extraction.blocks) {
        blocks += when (block) {
            is RenderBlock.Text -> {
                val normalized = normalizeMathDelimiters(block.markdown)
                // Option/subpart hard breaks run on SETTLED and LIVE blocks
                // alike: the transform only fires on complete line-start
                // markers, so a half-streamed line is a safe no-op, and the
                // options separate as soon as their lines exist.
                val optioned = normalizeOptionLines(normalized)
                val repaired = if (repairDangling) hideUnmatchedEmphasis(optioned) else optioned
                block.copy(markdown = repaired)
            }
            else -> block
        }
    }
    return ProcessedSegment(blocks, extraction.nextOrdinal)
}

/** Append-only cache for one streaming message. Caller owns it on the UI thread. */
internal class StreamingRenderCache {
    private var seeded = false
    private var lastText = ""
    private var lastBody = ""
    private var lastHadCaret = false
    private var settled: List<RenderBlock> = emptyList()
    private var activeBody = ""
    private var activeBlocks: List<RenderBlock> = emptyList()
    private var nextOrdinal = 0
    private var lastBlocks: List<RenderBlock> = emptyList()

    fun blocks(text: String, streaming: Boolean): List<RenderBlock> {
        if (!streaming) {
            reset()
            return buildRenderBlocks(text, streaming = false)
        }

        val hadCaret = hasStreamingCaret(text)
        val body = if (hadCaret) text.dropLast(1) else text
        if (seeded && text == lastText) return lastBlocks

        // Only the caret changed between patches.
        if (seeded && body == lastBody) {
            if (hadCaret != lastHadCaret) {
                activeBlocks = liveBlocks(activeBody, hadCaret)
                lastHadCaret = hadCaret
                lastText = text
                lastBlocks = settled + activeBlocks
            }
            return lastBlocks
        }

        val appendOnly = seeded &&
            body.length >= lastBody.length &&
            !body.contains('\r') &&
            body.startsWith(lastBody)
        if (!appendOnly) {
            seed(body, hadCaret)
            return lastBlocks
        }

        val delta = body.substring(lastBody.length)
        // A safe split boundary leaves the active tail self-contained, so it
        // can be rescanned without touching the settled prefix.
        val candidate = activeBody + delta
        val (newSettled, newActive) = splitForStreaming(candidate)
        if (newSettled.isNotEmpty()) {
            val merged = ArrayList<RenderBlock>(settled.size + newSettled.size)
            merged += settled
            for (segment in newSettled) {
                val processed = processSegment(segment, false, nextOrdinal, true)
                nextOrdinal = processed.nextOrdinal
                merged += processed.blocks
            }
            settled = merged
        }
        activeBody = newActive
        activeBlocks = liveBlocks(activeBody, hadCaret)
        lastText = text
        lastBody = body
        lastHadCaret = hadCaret
        lastBlocks = settled + activeBlocks
        return lastBlocks
    }

    private fun seed(body: String, hadCaret: Boolean) {
        reset()
        val (segments, active) = splitForStreaming(body)
        var ordinal = 0
        val blocked = ArrayList<RenderBlock>(segments.size)
        for (segment in segments) {
            val processed = processSegment(segment, false, ordinal, true)
            ordinal = processed.nextOrdinal
            blocked += processed.blocks
        }
        settled = blocked
        activeBody = active
        activeBlocks = liveBlocks(active, hadCaret)
        nextOrdinal = ordinal
        lastText = if (hadCaret) body + STREAM_CARET else body
        lastBody = body
        lastHadCaret = hadCaret
        lastBlocks = settled + activeBlocks
        seeded = true
    }

    private fun reset() {
        seeded = false
        lastText = ""
        lastBody = ""
        lastHadCaret = false
        settled = emptyList()
        activeBody = ""
        activeBlocks = emptyList()
        nextOrdinal = 0
        lastBlocks = emptyList()
    }

    private fun liveBlocks(body: String, hadCaret: Boolean): List<RenderBlock> {
        if (body.isEmpty()) {
            return if (hadCaret) {
                listOf(RenderBlock.Text(STREAM_CARET, streaming = true, plain = true))
            } else {
                emptyList()
            }
        }
        // Keep SVG in the diagram pipeline: raw XML must never be shown.
        if (body.contains("<svg", ignoreCase = true)) {
            return richActive(body, hadCaret)
        }
        return when (activeTailRenderMode(body)) {
            ActiveTailRenderMode.RICH -> richActive(body, hadCaret)
            ActiveTailRenderMode.PLAIN -> listOf(
                RenderBlock.Text(displayText(body, hadCaret), streaming = true, plain = true),
            )
            ActiveTailRenderMode.PLAIN_MONOSPACE -> listOf(
                RenderBlock.Text(
                    markdown = displayText(body, hadCaret),
                    streaming = true,
                    plain = true,
                    monospace = true,
                ),
            )
        }
    }

    private fun richActive(body: String, hadCaret: Boolean): List<RenderBlock> {
        return processSegment(displayText(body, hadCaret), true, nextOrdinal, true).blocks
    }

    private fun displayText(body: String, hadCaret: Boolean): String =
        if (hadCaret) body + STREAM_CARET else body
}

/** Stable keys: diagrams by ordinal, one live tail, settled text by content. */
internal fun renderBlockKeys(blocks: List<RenderBlock>): List<String> {
    val occurrences = HashMap<String, Int>()
    return blocks.map { block ->
        val base = when (block) {
            is RenderBlock.Text -> when {
                block.streaming -> "stream-tail"
                block.plain -> "plain-" + block.markdown.hashCode() + "-" + block.markdown.length
                else -> "text-" + block.markdown.hashCode() + "-" + block.markdown.length
            }
            is RenderBlock.Diagram -> "diagram-" + block.ordinal
            is RenderBlock.DiagramOpen -> "diagram-open-" + block.ordinal
            is RenderBlock.DiagramInvalid -> "diagram-invalid-" + block.ordinal
        }
        val seen = occurrences[base] ?: 0
        occurrences[base] = seen + 1
        if (seen == 0) base else base + "#" + seen
    }
}