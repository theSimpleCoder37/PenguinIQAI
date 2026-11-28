package com.penguiniq.ai.ui.markdown

import com.mikepenz.markdown.model.MarkdownState
import com.mikepenz.markdown.model.State
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A already-parsed settled document, exposed as a [MarkdownState].
 *
 * The markdown library keeps parse state per composition. A LazyColumn throws
 * that state away when an item leaves the viewport, so scrolling back re-parses
 * the whole message and briefly renders an empty (zero-height) block. This
 * wrapper holds the library's own [State.Success] (AST + reference-link handler)
 * in a process-wide LRU so a re-entry renders immediately.
 */
internal class CachedMarkdownState(
    private val success: State.Success,
) : MarkdownState {
    private val stateFlow = MutableStateFlow<State>(success)

    override val state: StateFlow<State> get() = stateFlow

    // Markdown renders reference links through State.Success's own handler;
    // this flow is only for callers that inspect links directly.
    override val links: StateFlow<Map<String, String>> = MutableStateFlow(emptyMap())

    override suspend fun parse(): State = success
}

/** Process-wide, bounded cache of parsed settled markdown documents. */
internal object MarkdownParseCache {
    private const val MAX_CACHED = 24
    private val cache = object : LinkedHashMap<String, CachedMarkdownState>(MAX_CACHED, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedMarkdownState>): Boolean =
            size > MAX_CACHED
    }

    /** Returns the cached document, or null when it has not been parsed yet. */
    fun get(content: String): CachedMarkdownState? = synchronized(cache) { cache[content] }

    /** Stores a parse result that already finished in a composition. */
    fun put(content: String, success: State.Success) {
        synchronized(cache) { cache[content] = CachedMarkdownState(success) }
    }

    /** Test-only: drops every cached document. */
    fun clearForTests() {
        synchronized(cache) { cache.clear() }
    }

    /** Test-only: current number of retained documents. */
    fun sizeForTests(): Int = synchronized(cache) { cache.size }
}