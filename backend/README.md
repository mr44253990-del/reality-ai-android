# Reality AI backend

Small FastAPI backend for the Reality AI Android app. The app works fully
on-device without it; the backend only adds a cloud chat passthrough, a
server-side agents mirror, and a reconstruction job queue.

## Run

```bash
cp .env.example .env   # add OPENAI_API_KEY for cloud chat
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
# or: docker compose up --build
```

## Endpoints

| Route | What it does |
| --- | --- |
| `GET /health` | Liveness + whether a provider key is configured. |
| `POST /chat` | OpenAI-compatible passthrough. 503 when no key is set — never a fake answer. |
| `POST /agents/run` | Mirrors the on-device orchestrator. Research/translation use the provider; vision/spatial/memory/diagnostic/automation honestly report `not_available_on_backend` (they run on-device). |
| `POST /reconstruction/jobs` | Creates a job with status `QUEUED`. |
| `GET /reconstruction/jobs/{id}` | Job status. |
| `POST /reconstruction/jobs/{id}/start` | 501: photogrammetry needs a cloud GPU worker, which is not provisioned. No fake mesh. |
| `WS /ws` | Streams chat tokens as `{"type": "token", "text": "..."}` ending with `{"type": "done"}`; reports `{"type": "error"}` when no provider is configured. Polling fallback: `POST /chat`. |

## Tests

```bash
pip install -r requirements.txt
python -m pytest tests/ -q
```
