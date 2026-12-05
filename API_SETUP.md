# API_SETUP.md — Configuring an AI provider for REALITY AI

## Where settings live (Android app)

In the app: **Settings** screen. Fields, all stored in Preferences DataStore (`reality_ai_settings`, see `data/local/SettingsStore.kt`):

| Setting | Key in DataStore | Notes |
|---|---|---|
| Provider | `provider` | `offline` / `openai_compatible` / `gemini` / `ollama` (default: `offline`) |
| Model | `model` | Free text; blank → documented default for the provider (below) |
| Base URL | `base_url` | Free text; blank → documented default for the provider (below) |
| API key | `api_key_encrypted` | AES-256/GCM-encrypted with an Android KeyStore key (see SECURITY.md). The Settings screen only ever shows whether a key is saved, never the key itself. |
| Offline only | `offline_only` | Default `true`. When on, no provider is used even if one is configured. |
| On-device models | `on_device_models` | Default `true`. |

**No keys in the repo.** The workspace `.gitignore` excludes `local.properties`, `*.keystore`, `*.jks`, and `.env`. Never paste a key into code, Gradle files, or chat logs.

## Provider options

All three cloud/local providers go through the same `OpenAiCompatibleProvider` (Retrofit/OkHttp chat-completions client). The key is sent only as an HTTP `Bearer` header, never in the request body (covered by `OpenAiCompatibleProviderTest`).

### 1. OpenAI-compatible API

- **Provider:** `OpenAI-compatible API`
- **Base URL (default):** `https://api.openai.com/v1/`
- **Model (default):** `gpt-4o-mini`
- **Key:** required — paste your provider's API key in Settings. Any OpenAI-compatible endpoint works by changing the base URL (e.g. a third-party gateway); the app just needs a `/chat/completions` endpoint.
- **Needs:** internet + a key. Without a key the Assistant/Agents report "no provider configured" instead of answering.

### 2. Google Gemini (via its OpenAI-compatible endpoint)

- **Provider:** `Google Gemini`
- **Base URL (default):** `https://generativelanguage.googleapis.com/v1beta/openai/`
- **Model (default):** `gemini-2.0-flash`
- **Key:** required — a Google AI Studio (Gemini) API key, pasted in Settings.
- **Needs:** internet + a key. This uses Gemini's OpenAI-compatibility layer, not the native Gemini SDK — that is why one provider implementation serves all three options.

### 3. Ollama (local server, no key)

- **Provider:** `Ollama (local server)`
- **Base URL (default):** `http://10.0.2.2:11434/v1/` — this is the Android emulator's alias for the host machine's `localhost`. On a physical phone this default will **not** reach a PC; set the base URL to the PC's LAN address (e.g. `http://192.168.1.10:11434/v1/`).
- **Model (default):** `llama3.1` — must be pulled on the Ollama server first (`ollama pull llama3.1`).
- **Key:** none needed. Ollama is "configured" as soon as it is selected (and Offline-only is off).
- **Needs:** a reachable Ollama server. No key, no account.

### 4. Offline only (default)

- **Provider:** `Offline only`
- **Key:** none. The Assistant and cloud agents say plainly that no provider is configured; on-device features keep working (see below).

## What works offline vs what needs a key

| Feature | No key / offline | Needs a provider key (or Ollama) |
|---|---|---|
| Reality Scanner (ML Kit detection/labelling/OCR) | ✅ Yes — fully on-device | — |
| Image Intelligence | ✅ Yes | — |
| Visual Memory / History / Database | ✅ Yes | — |
| Translator (ML Kit on-device) | ✅ Yes, **after** a one-time ~30 MB model download per language (needs internet once, Wi-Fi recommended; ML Kit exposes no reliable download percentage, so the UI shows state, not a fake %) | — |
| Document Scanner (Latin OCR) | ✅ Yes | — |
| Learning cards (hand-written) | ✅ Yes | Full AI explanations need a provider |
| Spatial World / AR anchors (manual notes + AR where supported) | ✅ Yes | — |
| 3D Model Viewer | ✅ Yes (local files; a URL model needs internet to download) | — |
| Diagnostics observations / hazards / generic steps | ✅ Yes | AI hypothesis only |
| Knowledge Graph | ✅ Yes | AI summaries only |
| AI Assistant chat | ❌ Reports "no provider configured" | ✅ Yes |
| AI Agents — Vision / Spatial / Memory / Reasoning / Automation | ✅ Yes (on-device or local rules) | — |
| AI Agents — Research / Translation | ❌ Report unavailable | ✅ Yes |
| AI Agents — Diagnostic (AI hypothesis part) | Partial (rule-based observations only) | ✅ Yes for the hypothesis |

**Bengali:** ML Kit Translate supports Bengali (`bn`) on-device. Bengali **OCR is not supported** by ML Kit — the Document Scanner and camera OCR read Latin script only. Bengali speech recognition/TTS availability is per-device and UNVERIFIED — the app checks at runtime and says so when unavailable.

## Backend `.env` (FastAPI — optional, separate from the app)

The backend is optional; the app works fully on-device without it. Its key comes from its own environment, never from the Android app.

```bash
cd backend
cp .env.example .env   # then edit .env
```

`backend/.env.example`:

```
OPENAI_API_KEY=<redacted>
OPENAI_BASE_URL=https://api.openai.com/v1
DEFAULT_MODEL=gpt-4o-mini
```

- `OPENAI_API_KEY` — required for `POST /chat`, `WS /ws`, and the backend `research`/`translation` agents. Without it those return **503** / `not_available_on_backend` honestly — never a fake answer. `GET /health` reports `provider_configured: false`.
- `OPENAI_BASE_URL` — default `https://api.openai.com/v1`; change for any OpenAI-compatible endpoint.
- `DEFAULT_MODEL` — default `gpt-4o-mini`.
- `.env` is git-ignored (`.env`, `.env.*` except `.env.example`). Never commit a real key. In Docker, `docker-compose.yml` loads `.env` via `env_file`.
- The backend's in-memory reconstruction job store is not persisted across restarts, and reconstruction execution returns 501 (no GPU worker provisioned).

## Troubleshooting

- **"No AI provider is configured"** — check Settings: provider is not `offline`, **Offline only is off**, and (for OpenAI/Gemini) a key is saved. `AiProviderFactory.describeStatus()` is the exact status string the Assistant/Agents screens show.
- **Ollama works on the emulator but not on the phone** — the default `10.0.2.2` only works on the emulator; use the PC's LAN IP on a real phone, and make sure the phone and PC are on the same network.
- **Translation says the model is missing** — download it from the Translator screen; it is ~30 MB per language and needs internet once.
- **Assistant answers but tools don't run** — tool calls are executed locally by `LocalToolExecutor` and shown in chat history (`chat_messages.toolCallJson`); only the four approved tools exist (`saveMemory`, `searchMemory`, `createReminder`, `exportReport`). Anything else is refused.
