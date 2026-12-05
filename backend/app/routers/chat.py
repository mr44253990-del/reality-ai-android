"""POST /chat — provider adapter passthrough (key from env, never from the app)."""

import httpx
from fastapi import APIRouter, HTTPException

from ..provider import ChatRequest, ChatResponse, chat_once, provider_configured

router = APIRouter(prefix="/chat", tags=["chat"])


@router.post("", response_model=ChatResponse)
async def chat(request: ChatRequest) -> ChatResponse:
    if not provider_configured():
        raise HTTPException(
            status_code=503,
            detail="No AI provider is configured on the backend (OPENAI_API_KEY is empty).",
        )
    try:
        return await chat_once(request)
    except httpx.HTTPStatusError as exc:
        raise HTTPException(
            status_code=502,
            detail=f"Provider error (HTTP {exc.response.status_code}).",
        ) from exc
    except (httpx.HTTPError, RuntimeError) as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc
