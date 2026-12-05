"""OpenAI-compatible provider adapter.

The API key comes from the OPENAI_API_KEY environment variable only — it is
never hard-coded and never accepted from the Android app. When no key is
configured every chat call fails honestly with 503 instead of faking an answer.
"""

import json
import os
from typing import AsyncIterator, Optional

import httpx
from pydantic import BaseModel, Field


class ChatMessage(BaseModel):
    role: str
    content: str


class ChatRequest(BaseModel):
    messages: list[ChatMessage]
    model: Optional[str] = None
    temperature: float = 0.2


class ChatResponse(BaseModel):
    reply: str
    model: str


def provider_configured() -> bool:
    return bool(os.environ.get("OPENAI_API_KEY"))


def base_url() -> str:
    return os.environ.get("OPENAI_BASE_URL", "https://api.openai.com/v1").rstrip("/")


def default_model() -> str:
    return os.environ.get("DEFAULT_MODEL", "gpt-4o-mini")


async def chat_once(request: ChatRequest) -> ChatResponse:
    """One non-streaming chat completion via the configured provider."""
    api_key = os.environ.get("OPENAI_API_KEY")
    if not api_key:
        raise RuntimeError("No provider API key configured (OPENAI_API_KEY is empty).")
    model = request.model or default_model()
    payload = {
        "model": model,
        "messages": [m.model_dump() for m in request.messages],
        "temperature": request.temperature,
    }
    async with httpx.AsyncClient(timeout=60.0) as client:
        response = await client.post(
            f"{base_url()}/chat/completions",
            json=payload,
            headers={"Authorization": f"Bearer {api_key}"},
        )
        response.raise_for_status()
        data = response.json()
    choices = data.get("choices") or []
    message = (choices[0].get("message") or {}) if choices else {}
    reply = (message.get("content") or "").strip()
    if not reply:
        raise RuntimeError("Provider returned an empty reply.")
    return ChatResponse(reply=reply, model=model)


async def chat_stream(request: ChatRequest) -> AsyncIterator[str]:
    """Yields reply text chunks (OpenAI SSE `data:` lines) as they arrive."""
    api_key = os.environ.get("OPENAI_API_KEY")
    if not api_key:
        raise RuntimeError("No provider API key configured (OPENAI_API_KEY is empty).")
    model = request.model or default_model()
    payload = {
        "model": model,
        "messages": [m.model_dump() for m in request.messages],
        "temperature": request.temperature,
        "stream": True,
    }
    async with httpx.AsyncClient(timeout=120.0) as client:
        async with client.stream(
            "POST",
            f"{base_url()}/chat/completions",
            json=payload,
            headers={"Authorization": f"Bearer {api_key}"},
        ) as response:
            response.raise_for_status()
            async for line in response.aiter_lines():
                if not line.startswith("data:"):
                    continue
                data = line[5:].strip()
                if data == "[DONE]":
                    break
                try:
                    chunk = json.loads(data)
                except json.JSONDecodeError:
                    continue
                delta = ((chunk.get("choices") or [{}])[0].get("delta") or {}).get("content")
                if delta:
                    yield delta
