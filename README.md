# REALITY AI — Android App

**REALITY AI** is a physical-world intelligence app for Android: point the camera at the real world and the app identifies what it sees, reads text, translates it, remembers it, places notes in space with AR, and answers questions about it with an AI assistant. It is built for Rakibul (no computer; the app UI is in English).

> **Honest status, 2026-12-05:** all Android code is written but **has never been compiled**. This VM has no Java, Gradle, or Android SDK, so no local build was possible. Nothing Android here may be called working until GitHub Actions CI compiles it and the tests run. See [TESTING_REPORT.md](TESTING_REPORT.md) and [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md). The FastAPI backend is the exception: its author reports **8/8 pytest tests passing** (see [TESTING_REPORT.md](TESTING_REPORT.md) — reported, not re-verified by this docs pass).

## What it does

| Area | What the user gets |
|---|---|
| Reality Scanner | Live camera analysis — ML Kit object detection, image labelling, Latin-script OCR — with bounding-box overlays; tap to save a scan as a memory. |
| Image Intelligence | Pick a gallery photo: labels, objects, OCR, colour summary, similar saved memories, two-image comparison. |
| Visual Memory | Saved scans in Room, keyword/label search, history timeline, note editing, JSON/text export. Search is keyword matching, **not** semantic/vector search. |
| Translator | On-device ML Kit translation (incl. Bengali `bn`, ~30 MB model download per language), auto language detection, TTS readout, speech input, live camera OCR mode. |
| Diagnostics | Camera/sensor/device checks; observations are only what ML Kit actually detected; an AI hypothesis appears only when a provider is configured — never invented. |
| Document Scanner | Camera/gallery → OCR → editable text → save as memory / share. Latin script only (see limits). |
| Learning | Hand-written on-device learning cards for ~20 common labels, plus a generic fallback. |
| Spatial World | ARCore AR view (capability-gated, with a manual room-notes fallback), anchors, distance measurement, depth reported only once a session exists. |
| 3D Model Viewer | SceneView viewer for `.glb`/`.gltf` models from a file or URL. |
| AI Assistant | Chat with an OpenAI-compatible / Gemini / Ollama provider, tool calls (save/search memory, reminders, export report), scanner context, voice input/output. |
| AI Agents | 8-agent orchestrator (vision, spatial, research, diagnostic, translation, memory, reasoning, automation) with keyword routing, step limit, and per-agent timeout. |
| Knowledge Graph | Nodes + typed edges (`IS_A`, `PART_OF`, `FOUND_WITH`), keyword search. |
| Backend (optional) | FastAPI: cloud chat passthrough, agents mirror, reconstruction job queue, streaming WebSocket. The app works fully on-device without it. |

## Feature status (summary)

Full table with the exact status vocabulary in [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md). The short version: every Android feature is at best **PARTIALLY IMPLEMENTED — code written, compile unverified, CI pending**. Known hard limits: **Bengali OCR is NOT IMPLEMENTED** (ML Kit does not support it); **3D reconstruction is NOT IMPLEMENTED** (backend returns 501 by design — job queue only, no fake mesh); **memory location capture is NOT IMPLEMENTED** (lat/lng stay null); **on-device translation is NOT wired into TranslationAgent** (it uses the cloud provider); AR/depth is **BLOCKED BY HARDWARE** on devices without ARCore/Depth API (fallback: manual notes).

## Architecture (summary)

MVVM + Clean Architecture, Jetpack Compose + Navigation Compose, Hilt DI, Room 2.6.1 (database v3, 6 entities), Preferences DataStore with an AES-256/GCM-encrypted API key (Android KeyStore). One provider abstraction (`AiProvider`) serves OpenAI-compatible, Gemini (via its OpenAI-compatible endpoint), and Ollama. The data flow is **SEE → PERCEIVE → UNDERSTAND → REASON → REMEMBER → ASSIST → ACT**. Full detail in [ARCHITECTURE.md](ARCHITECTURE.md).

## Project layout

```
reality-ai/                 Android app (Gradle, Kotlin 2.0.21, AGP 8.6.1)
  app/src/main/java/com/rakibul/realityai/
    data/                   Room, DataStore, ML Kit vision, AI providers, memory, knowledge
    domain/                 agents, diagnostics, translation, spatial, learning
    ui/                     Compose screens + ViewModels (home, scanner, assistant, …)
    di/                     Hilt modules (AppModule, VisionModule, SpatialModule)
    navigation/             Routes.kt, NavGraph.kt
  app/src/test/             JVM unit tests (9 files, 55 @Test methods)
  app/src/androidTest/      1 instrumented Room test (4 tests)
backend/                    FastAPI app (Python 3.12): /health, /chat, /agents/run,
                            /reconstruction/jobs, WS /ws; tests/ (8 pytest tests)
TECHNICAL_RESEARCH.md       Version research (2026-12-05, official sources only)
```

## Quickstart

```bash
# Android (needs JDK 17 + Android SDK — see BUILD_INSTRUCTIONS.md)
cd reality-ai
./gradlew assembleDebug          # debug APK
./gradlew testDebugUnitTest      # unit tests

# Backend (optional; app works without it)
cd backend
cp .env.example .env             # add OPENAI_API_KEY for cloud chat
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
# or: docker compose up --build
```

Configure the AI provider in the app under **Settings → Provider** (see [API_SETUP.md](API_SETUP.md)). No keys belong in the repo — the Android key lives encrypted in DataStore on-device; the backend key lives in `.env` (git-ignored).

## Docs in this folder

- [ARCHITECTURE.md](ARCHITECTURE.md) — modules, data flow, Room schema, DI, navigation, provider abstraction, orchestrator
- [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) — milestones done vs remaining, in order
- [API_SETUP.md](API_SETUP.md) — provider configuration, offline vs key-needed, key storage
- [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md) — prerequisites, local build, GitHub Actions
- [TESTING_REPORT.md](TESTING_REPORT.md) — actual tests found, what was/was not verified
- [SECURITY.md](SECURITY.md) — permissions, encryption, local-first data, deletion, network rules
- [TECHNICAL_RESEARCH.md](TECHNICAL_RESEARCH.md) — version research and known conflicts (e.g. targetSdk 35 in the scaffold vs Play's API 36 mandate — a follow-up, not a Play release)

## Known follow-ups (not done)

1. **CI build has never run** — no `.github/workflows` file exists in this workspace yet; creating the repo + Actions workflow is still to do.
2. **targetSdk is 35** in the scaffold; research recommends 36 for Play (see [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md)). This debug APK is not a Play release.
3. SceneView 2.3.0 was chosen to match Kotlin 2.0.21 — do not upgrade to SceneView 4.x without the toolchain upgrade in [TECHNICAL_RESEARCH.md](TECHNICAL_RESEARCH.md) §8/§15.
