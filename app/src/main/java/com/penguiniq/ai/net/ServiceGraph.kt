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
 * manual paths opt into the mock explicitly. Phase 5 flips the ViewModel to
 * the real facade; until then the mock stays visibly flagged, never silent.
 */

object AiServiceGraph {
    /**
     * @param real the network-backed facade, or null when no provider is
     * wired yet (current state until Phase 5).
     * @param enableMock explicit opt-in for the fake. Must be false in the
     * production path; a real failure never falls back to it.
     */
    fun create(real: StreamingFacade?, enableMock: Boolean): AiService {
        if (real != null) return real.asAiService()
        require(enableMock) { "no real provider and mocks are disabled" }
        return MockAiService()
    }
}
