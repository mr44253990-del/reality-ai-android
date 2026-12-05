"""Reality AI backend — FastAPI app.

Small on purpose: a chat passthrough, an agents mirror, a reconstruction
job queue, and a WebSocket for streaming chat tokens. No keys in code;
everything secret comes from the environment.
"""

import json

from fastapi import FastAPI, WebSocket, WebSocketDisconnect
from fastapi.middleware.cors import CORSMiddleware

from .provider import ChatMessage, ChatRequest, chat_stream, provider_configured
from .routers import agents as agents_router
from .routers import chat as chat_router
from .routers import reconstruction as reconstruction_router

app = FastAPI(title="Reality AI backend", version="1.0.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(chat_router.router)
app.include_router(agents_router.router)
app.include_router(reconstruction_router.router)


@app.get("/health")
def health() -> dict:
    return {"status": "ok", "provider_configured": provider_configured()}


@app.websocket("/ws")
async def websocket_chat(websocket: WebSocket) -> None:
    """Streams chat tokens as {"type": "token", "text": "..."}.

    Send one JSON message: {"messages": [{"role": "user", "content": "..."}]}.
    Ends with {"type": "done"} or {"type": "error", "message": "..."}.
    When no provider is configured the socket reports the error honestly
    instead of streaming a fabricated answer. Polling fallback: POST /chat.
    """
    await websocket.accept()
    try:
        while True:
            raw = await websocket.receive_text()
            try:
                payload = json.loads(raw)
                request = ChatRequest(
                    messages=[ChatMessage(**m) for m in payload.get("messages", [])],
                    model=payload.get("model"),
                )
            except Exception as exc:  # noqa: BLE001 - report bad input to the client
                await websocket.send_json({"type": "error", "message": f"Bad request: {exc}"})
                continue
            if not provider_configured():
                await websocket.send_json(
                    {
                        "type": "error",
                        "message": "No AI provider is configured on the backend (OPENAI_API_KEY is empty).",
                    },
                )
                continue
            try:
                async for chunk in chat_stream(request):
                    await websocket.send_json({"type": "token", "text": chunk})
                await websocket.send_json({"type": "done"})
            except Exception as exc:  # noqa: BLE001 - stream the failure, don't crash the socket
                await websocket.send_json({"type": "error", "message": str(exc)})
    except WebSocketDisconnect:
        return
