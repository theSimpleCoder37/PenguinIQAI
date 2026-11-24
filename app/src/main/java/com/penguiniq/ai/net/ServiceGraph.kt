package com.penguiniq.ai.net

import com.penguiniq.ai.data.AiService
import com.penguiniq.ai.data.MockAiService

/*
 * Phase 4 — Service selection (UI-free).
 *
 * Mock implementations must never be an implicit production dependency and
 * must never answer after a real network failure. All selection flows
 * through this factory so the choice is explicit and greppable:
 * production passes a real [StreamingFacade] with mocks disabled; debug or
 * manual paths opt into the mock explicitly.
 *
 * Status note: as of Phase 7 the production ViewModel wires
 * [RealStreamingFacade] directly. This factory is now used only by tests
 * (Phase4TransportTest) and by any future debug entry point that needs to
 * select between the two implementations. MockAiService therefore stays in
 * the codebase as a test double — it is no longer a production fallback.
 */

object AiServiceGraph {
    /**
     * @param real the network-backed facade, or null when no provider is
     * wired. The production ViewModel injects a real facade directly, so this
     * parameter exists for tests and future debug entry points.
     * @param enableMock explicit opt-in for the fake. Must be false in the
     * production path; a real failure never falls back to it.
     */
    fun create(real: StreamingFacade?, enableMock: Boolean): AiService {
        if (real != null) return real.asAiService()
        require(enableMock) { "no real provider and mocks are disabled" }
        return MockAiService()
    }
}
