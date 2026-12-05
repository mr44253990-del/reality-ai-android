"""POST /agents/run — server-side mirror of the on-device orchestrator.

Research / translation / reasoning run through the configured provider when
one exists. Vision, Spatial, Memory, Diagnostic and Automation are
on-device agents: the backend has no camera, no Room database and no local
tools, so it reports them honestly as not available on the backend instead
of faking results.
"""

from typing import Optional

import httpx
from fastapi import APIRouter
from pydantic import BaseModel

from ..provider import ChatMessage, ChatRequest, chat_once, provider_configured

router = APIRouter(prefix="/agents", tags=["agents"])

ON_DEVICE_AGENTS = {"vision", "spatial", "memory", "diagnostic", "automation"}
CLOUD_AGENTS = {"research", "translation", "reasoning"}
ALL_AGENTS = ["vision", "spatial", "research", "diagnostic", "translation", "memory", "reasoning", "automation"]


class AgentRunRequest(BaseModel):
    task: str
    agents: Optional[list[str]] = None


class AgentRunResult(BaseModel):
    agent: str
    status: str  # "succeeded" | "not_available_on_backend" | "failed"
    summary: str
    details: str = ""


class AgentRunResponse(BaseModel):
    results: list[AgentRunResult]


def route_task(task: str) -> list[str]:
    """Same keyword routing as the on-device AgentOrchestrator."""
    lower = task.lower()
    roles: list[str] = []
    if "translat" in lower:
        roles.append("translation")
    if "remember" in lower or "memory" in lower or "recall" in lower:
        roles.append("memory")
    if "research" in lower or "find out" in lower or "search the web" in lower:
        roles.append("research")
    if "scan" in lower or "what is this" in lower or "what do you see" in lower:
        roles.append("vision")
    if "measure" in lower or "room" in lower or "anchor" in lower:
        roles.append("spatial")
    if "remind" in lower or "export" in lower or "save" in lower:
        roles.append("automation")
    if "diagnos" in lower or "health" in lower or "status" in lower or "check" in lower:
        roles.append("diagnostic")
    if not roles:
        roles.append("reasoning")
    return roles


@router.post("/run", response_model=AgentRunResponse)
async def run_agents(request: AgentRunRequest) -> AgentRunResponse:
    selected = [a.lower() for a in request.agents] if request.agents else route_task(request.task)
    selected = [a for a in selected if a in ALL_AGENTS][:8]
    results: list[AgentRunResult] = []
    for agent in selected:
        if agent in ON_DEVICE_AGENTS:
            results.append(
                AgentRunResult(
                    agent=agent,
                    status="not_available_on_backend",
                    summary=f"The {agent} agent runs on-device only.",
                    details=(
                        "The backend has no camera, no on-device database and no local tools, "
                        "so this agent cannot run here. Run it in the Android app instead."
                    ),
                ),
            )
            continue
        if agent == "reasoning":
            steps = [
                f"Understand the request: {request.task}",
                "Check on-device context (latest scan, saved anchors, memories).",
                "Run the relevant agent(s) for the request.",
                "Summarize what was actually found — and say what is still missing.",
            ]
            results.append(
                AgentRunResult(
                    agent=agent,
                    status="succeeded",
                    summary="[Local plan — no cloud model used] " + "; ".join(steps),
                    details="\n".join(f"{i + 1}. {step}" for i, step in enumerate(steps)),
                ),
            )
            continue
        # research / translation need the provider.
        if not provider_configured():
            results.append(
                AgentRunResult(
                    agent=agent,
                    status="not_available_on_backend",
                    summary=f"{agent.capitalize()} unavailable — no AI provider configured on the backend.",
                    details="Set OPENAI_API_KEY on the backend to enable it. Nothing was looked up.",
                ),
            )
            continue
        system = (
            "Translate the following text. Return only the translation."
            if agent == "translation"
            else "You are a careful research assistant. Answer concisely and say when you are unsure."
        )
        try:
            reply = await chat_once(
                ChatRequest(
                    messages=[
                        ChatMessage(role="system", content=system),
                        ChatMessage(role="user", content=request.task),
                    ],
                ),
            )
            results.append(
                AgentRunResult(agent=agent, status="succeeded", summary=reply.reply[:300], details=reply.reply),
            )
        except (httpx.HTTPError, RuntimeError) as exc:
            results.append(
                AgentRunResult(agent=agent, status="failed", summary=f"{agent.capitalize()} failed.", details=str(exc)),
            )
    return AgentRunResponse(results=results)
