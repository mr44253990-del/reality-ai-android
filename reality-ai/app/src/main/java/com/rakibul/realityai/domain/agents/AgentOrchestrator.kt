package com.rakibul.realityai.domain.agents

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * Delegates a user task to the relevant agent(s), runs them sequentially,
 * validates results, enforces a step limit and a per-agent timeout, and
 * reports per-agent status. Agents never run in parallel (they share
 * on-device state) and a failure in one agent never silently fakes the
 * result of another — it is reported as FAILED/TIMEOUT/SKIPPED.
 */
class AgentOrchestrator(
    private val agents: List<Agent>,
    private val maxSteps: Int = DEFAULT_MAX_STEPS,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
) {
    companion object {
        const val DEFAULT_MAX_STEPS = 8
        const val DEFAULT_TIMEOUT_MS = 60_000L
    }

    /**
     * Keyword routing from a free-text task to agent roles. Deterministic
     * and unit-tested; when nothing matches, the Reasoning agent plans
     * the task instead of guessing.
     */
    fun routeTask(task: String): List<AgentRole> {
        val lower = task.lowercase()
        val roles = mutableListOf<AgentRole>()
        if ("translat" in lower) roles += AgentRole.TRANSLATION
        if ("remember" in lower || "memory" in lower || "recall" in lower) roles += AgentRole.MEMORY
        if ("research" in lower || "find out" in lower || "search the web" in lower) roles += AgentRole.RESEARCH
        if ("scan" in lower || "what is this" in lower || "what do you see" in lower) roles += AgentRole.VISION
        if ("measure" in lower || "room" in lower || "anchor" in lower) roles += AgentRole.SPATIAL
        if ("remind" in lower || "export" in lower || "save" in lower) roles += AgentRole.AUTOMATION
        if ("diagnos" in lower || "health" in lower || "status" in lower || "check" in lower) roles += AgentRole.DIAGNOSTIC
        if (roles.isEmpty()) roles += AgentRole.REASONING
        return roles.distinct()
    }

    /**
     * Runs [roles] in order (or the routed roles when empty). [onUpdate] is
     * called with RUNNING first, then with the final result, for every step.
     */
    suspend fun runTask(
        task: String,
        roles: List<AgentRole> = emptyList(),
        input: AgentInput? = null,
        onUpdate: (AgentRunResult) -> Unit = {},
    ): List<AgentRunResult> {
        val selected = if (roles.isEmpty()) routeTask(task) else roles
        val baseInput = input ?: AgentInput(task = task)
        val results = mutableListOf<AgentRunResult>()
        for ((index, role) in selected.withIndex()) {
            if (index >= maxSteps) {
                val skipped = AgentRunResult(
                    role = role,
                    status = AgentStatus.SKIPPED,
                    output = null,
                    error = "Step limit ($maxSteps) reached; this agent did not run.",
                    durationMs = 0,
                )
                results += skipped
                onUpdate(skipped)
                continue
            }
            val agent = agents.find { it.role == role }
            if (agent == null) {
                val failed = AgentRunResult(
                    role = role,
                    status = AgentStatus.FAILED,
                    output = null,
                    error = "Agent $role is not available in this build.",
                    durationMs = 0,
                )
                results += failed
                onUpdate(failed)
                continue
            }
            onUpdate(
                AgentRunResult(role, AgentStatus.RUNNING, null, null, 0),
            )
            val start = System.currentTimeMillis()
            val result = try {
                val output = withTimeout(timeoutMs) { agent.run(baseInput) }
                val duration = System.currentTimeMillis() - start
                if (output.summary.isBlank()) {
                    AgentRunResult(role, AgentStatus.FAILED, output, "Agent returned an empty result.", duration)
                } else {
                    AgentRunResult(role, AgentStatus.SUCCEEDED, output, null, duration)
                }
            } catch (e: TimeoutCancellationException) {
                AgentRunResult(
                    role = role,
                    status = AgentStatus.TIMEOUT,
                    output = null,
                    error = "Agent timed out after ${timeoutMs}ms.",
                    durationMs = System.currentTimeMillis() - start,
                )
            } catch (e: Exception) {
                AgentRunResult(
                    role = role,
                    status = AgentStatus.FAILED,
                    output = null,
                    error = e.message ?: "Agent failed (${e.javaClass.simpleName}).",
                    durationMs = System.currentTimeMillis() - start,
                )
            }
            results += result
            onUpdate(result)
        }
        return results
    }
}
