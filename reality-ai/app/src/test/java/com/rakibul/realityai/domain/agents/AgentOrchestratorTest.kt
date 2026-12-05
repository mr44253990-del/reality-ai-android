package com.rakibul.realityai.domain.agents

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Orchestrator tests: routing, step limit, timeout, result validation. No network. */
class AgentOrchestratorTest {

    private class FakeAgent(
        override val role: AgentRole,
        private val reply: String = "ok",
        private val delayMs: Long = 0,
    ) : Agent {
        override val description = "Fake agent for tests."
        override val allowedTools: Set<String> = emptySet()
        override suspend fun run(input: AgentInput): AgentOutput {
            if (delayMs > 0) delay(delayMs)
            return AgentOutput(summary = reply)
        }
    }

    private fun orchestrator(
        agents: List<Agent>,
        maxSteps: Int = 8,
        timeoutMs: Long = 60_000,
    ) = AgentOrchestrator(agents, maxSteps, timeoutMs)

    @Test
    fun `routeTask sends translation memory and measure tasks to the right agents`() {
        val orch = orchestrator(emptyList())
        assertEquals(listOf(AgentRole.TRANSLATION), orch.routeTask("Translate this to Bengali"))
        assertEquals(listOf(AgentRole.MEMORY), orch.routeTask("Remember where I put my keys"))
        assertEquals(listOf(AgentRole.SPATIAL), orch.routeTask("Measure the room"))
        assertEquals(listOf(AgentRole.DIAGNOSTIC), orch.routeTask("Check the app status"))
        assertEquals(listOf(AgentRole.REASONING), orch.routeTask("Plan my day"))
    }

    @Test
    fun `runTask runs agents in order and reports success`() = runTest {
        val orch = orchestrator(
            listOf(
                FakeAgent(AgentRole.MEMORY, "found 2 memories"),
                FakeAgent(AgentRole.REASONING, "plan ready"),
            ),
        )
        val results = orch.runTask("remember the meeting", roles = listOf(AgentRole.MEMORY, AgentRole.REASONING))
        assertEquals(2, results.size)
        assertEquals(AgentStatus.SUCCEEDED, results[0].status)
        assertEquals("found 2 memories", results[0].output?.summary)
        assertEquals(AgentStatus.SUCCEEDED, results[1].status)
    }

    @Test
    fun `runTask skips agents past the step limit`() = runTest {
        val orch = orchestrator(
            listOf(
                FakeAgent(AgentRole.MEMORY),
                FakeAgent(AgentRole.REASONING),
                FakeAgent(AgentRole.VISION),
            ),
            maxSteps = 2,
        )
        val results = orch.runTask(
            "test",
            roles = listOf(AgentRole.MEMORY, AgentRole.REASONING, AgentRole.VISION),
        )
        assertEquals(3, results.size)
        assertEquals(AgentStatus.SUCCEEDED, results[0].status)
        assertEquals(AgentStatus.SUCCEEDED, results[1].status)
        assertEquals(AgentStatus.SKIPPED, results[2].status)
        assertTrue(results[2].error!!.contains("Step limit"))
    }

    @Test
    fun `runTask times out a slow agent instead of hanging`() = runTest {
        val orch = orchestrator(
            listOf(FakeAgent(AgentRole.RESEARCH, delayMs = 5_000)),
            timeoutMs = 100,
        )
        val results = orch.runTask("research this", roles = listOf(AgentRole.RESEARCH))
        assertEquals(1, results.size)
        assertEquals(AgentStatus.TIMEOUT, results[0].status)
    }

    @Test
    fun `runTask fails an agent that returns an empty result`() = runTest {
        val orch = orchestrator(listOf(FakeAgent(AgentRole.VISION, reply = "   ")))
        val results = orch.runTask("test", roles = listOf(AgentRole.VISION))
        assertEquals(AgentStatus.FAILED, results[0].status)
        assertTrue(results[0].error!!.contains("empty"))
    }

    @Test
    fun `runTask reports a missing agent as failed, not fake success`() = runTest {
        val orch = orchestrator(listOf(FakeAgent(AgentRole.MEMORY)))
        val results = orch.runTask("test", roles = listOf(AgentRole.SPATIAL))
        assertEquals(AgentStatus.FAILED, results[0].status)
        assertTrue(results[0].error!!.contains("not available"))
    }
}
