# DEVELOPMENT_ROADMAP.md — REALITY AI

Status vocabulary (used exactly, per project honesty rules):

- **IMPLEMENTED** — code exists AND is wired into the UI (or, for the backend, code exists AND its reported tests pass). Never used for uncompiled Android code.
- **PARTIALLY IMPLEMENTED** — code exists and is wired in, but a material part is missing or unverified. All Android work is at best this until CI compiles it: **"code written, compile unverified — CI pending"**.
- **NOT IMPLEMENTED** — no working code for it (may be a deliberate, documented limit).
- **BLOCKED BY HARDWARE** — needs device capability the phone may not have (ARCore / Depth API / on-device speech data).
- **BLOCKED BY EXTERNAL SERVICE** — needs a service that is not provisioned (cloud GPU worker, provider account/key).
- **UNVERIFIED** — the files do not let this docs pass confirm or deny it.

Dates are 2026-12-05 unless noted. Sources: `hidden_files/{scaffold,vision,spatial,research}-log.md`, `TECHNICAL_RESEARCH.md`, and the code itself.

## Feature status table

| Feature | Status | Evidence / note |
|---|---|---|
| Technical research (versions, conflicts) | IMPLEMENTED | `TECHNICAL_RESEARCH.md` (464 lines, official sources, 2026-12-05). |
| Android scaffold (Gradle, Hilt, Room v1, theme, bottom nav, Settings) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. AGP 8.5.2 / Kotlin 2.0.21 / targetSdk 35. |
| Home screen (scanner hero, recent memories from Room) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. |
| Explore hub (20 features, Offline / Needs key labels) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. |
| Reality Scanner (CameraX + ML Kit ODT/labelling/OCR, overlays, save-to-memory) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. Publishes to `ScannerContextStore`. |
| Image Intelligence (gallery analysis, colour, similar memories, 2-image compare) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. |
| Visual Memory (Room, search, history, export, note edit/delete) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. Search is keyword `LIKE`, not semantic. |
| Translator screen (ML Kit on-device, TTS, speech input, camera OCR mode) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. Needs ~30 MB model download per language. |
| Diagnostics (observations/hazards/steps; AI hypothesis gated on provider) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. Hypothesis text is filled only via the assistant path; the screen itself directs the user to the Assistant (see vision log). |
| Document Scanner (OCR → editable text → save/share) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. Latin script only. |
| Learning cards (~20 hand-written cards + fallback) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. Full AI explanations need a provider. |
| Knowledge Graph (nodes, typed edges, search) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. |
| Local Database screen (counts, storage used, clear-all) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. |
| Spatial World / AR anchors + measurement | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. ARCore-gated; manual-notes fallback works without AR. |
| Depth occlusion | BLOCKED BY HARDWARE | Only when `session.isDepthModeSupported(AUTOMATIC)`; otherwise disabled with an honest "not supported" state. Depth is never faked. |
| 3D Model Viewer (SceneView 2.3.0, GLB/glTF file or URL) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. Highest compile-risk area per the spatial log (SceneView 2.3.0 Compose API surface). |
| AI Assistant (chat, tools, scanner context, voice in/out) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. Needs a provider + key (or Ollama) to answer; otherwise reports unconfigured. |
| AI Agents (8 agents + orchestrator) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. Unit tests exist for routing/timeout/step-limit. |
| Settings (provider/model/base URL, encrypted key, offline toggles) | PARTIALLY IMPLEMENTED | Code written, compile unverified — CI pending. |
| FastAPI backend: `/health`, `/chat`, `/agents/run`, `WS /ws` | IMPLEMENTED | Code exists; backend author reports 8/8 pytest tests passing (see TESTING_REPORT.md — reported, not re-verified here). |
| FastAPI backend: reconstruction job queue (`POST/GET /jobs`) | IMPLEMENTED | Same reported 8/8 pytest run covers queue + 501 behaviour. |
| Bengali OCR (ML Kit) | NOT IMPLEMENTED | ML Kit Text Recognition v2 supports only Latin/Chinese/Devanagari/Japanese/Korean. No `text-recognition-bengali` artifact exists. Alternatives (server Tesseract/PaddleOCR, custom LiteRT model) are future work. |
| 3D reconstruction (photogrammetry → mesh) | NOT IMPLEMENTED | Backend `POST /reconstruction/jobs/{id}/start` returns **501** by design; job queue only, no GPU worker provisioned, no fake mesh. BLOCKED BY EXTERNAL SERVICE for the real thing. |
| Memory location capture (lat/lng on memories) | NOT IMPLEMENTED | Fields exist in `visual_memories` but are always null; no location permission is requested and no location code was found. |
| On-device translation inside TranslationAgent | NOT IMPLEMENTED | `TranslationAgent` uses the cloud provider only; the ML Kit `TranslatorService` is not wired into it (spatial log). The Translator *screen* does use ML Kit. |
| MediaPipe object detection (80 COCO classes / fine labels) | NOT IMPLEMENTED | No MediaPipe dependency in the project; research only. ML Kit coarse categories are the v1 path. |
| Semantic / vector search over memories | NOT IMPLEMENTED | Keyword `LIKE` search only; embedding search is a documented future feature (ML Kit GenAI Embeddings is alpha, device requirements UNVERIFIED). |
| Live Stream Watch (standalone) | UNVERIFIED | Explore row exists but navigates to the Assistant route; no dedicated live-stream handling was found in `AssistantScreen.kt`. Do not claim it works. |
| File Understanding (standalone) | UNVERIFIED | Explore row exists but navigates to the Assistant route; no file-picker/file-reading code was found in the Assistant files surveyed. Do not claim it works. |
| Voice Interaction (standalone) | PARTIALLY IMPLEMENTED | No separate screen; voice input (SpeechRecognizer) + voice output (TTS) are implemented inside the Assistant screen and the Translator screen. Availability is device-dependent (BLOCKED BY HARDWARE on devices without speech services / voice data). |
| Bengali on-device speech recognition / TTS | UNVERIFIED | Code uses Android `SpeechRecognizer`/`TextToSpeech` with runtime availability checks; Bengali availability per device was not verified (research §11). |
| GitHub repo + GitHub Actions CI build | NOT IMPLEMENTED | No `.github/workflows` file exists in this workspace and no repo has been created from here. This is the next step — see below. |
| APK delivered to Rakibul | NOT IMPLEMENTED | No APK exists; none can exist until CI builds one. |
| Play Store release | NOT IMPLEMENTED | targetSdk is 35; Play requires 36 for new apps/updates since 31 Aug 2026 (extension ended 1 Nov 2026). Follow-up, not a blocker for a debug APK. |

## Milestones — done vs remaining, in order

### Done (2026-12-05)

1. **Research** — `TECHNICAL_RESEARCH.md`: versions verified against official docs; conflicts flagged (JDK 17 vs 21, targetSdk 35 vs 36, SceneView 4.x vs 2.3.0, MediaPipe minSdk 28 vs 26).
2. **Scaffold** — Gradle project, Hilt, Room v1 (`memory_items`, `knowledge_nodes`), theme (dark liquid-glass), bottom nav, Settings with encrypted key storage.
3. **Vision + memory + translation + diagnostics** — ML Kit analyzer, `visual_memories` (DB v2), Translator, Diagnostics engine, Learning cards, Document scanner, History, Database screen; 9 unit-test files + 1 instrumented test.
4. **Spatial + assistant + agents + backend** — SceneView viewer, ARCore spatial screen (DB v3: anchors, chat messages, edges), Assistant with tools, 8-agent orchestrator, FastAPI backend; backend author reports 8/8 pytest passing.
5. **Docs (this pass)** — README, ARCHITECTURE, ROADMAP, API_SETUP, BUILD_INSTRUCTIONS, TESTING_REPORT, SECURITY.

### Remaining, in order

1. **Create the GitHub repo and push `reality-ai/` + `backend/`** (no repo/CI files were created by this docs pass, per task scope). Decide whether the workspace `.gitignore` (which excludes `GOAL.md`, `hidden_files/`, etc.) is the repo ignore file.
2. **Add a GitHub Actions workflow** (JDK 17, per the scaffold — see BUILD_INSTRUCTIONS.md for the exact commands) and get the **first green build**. This is the single most important next step: it verifies Gradle sync, Kotlin compile, Hilt + Room KSP codegen, and runs the 55 unit tests.
3. **Fix whatever CI finds** — known risk points: SceneView 2.3.0 Compose API surface, material-icons-extended icon names, `ExposedDropdownMenuBox`/`menuAnchor()` signature in Material3 1.3, security-crypto alpha06 API, Coil 2.7.0 coordinates, Room migrations 1→2→3, `TranslatorLanguageTest` possibly needing the Android runtime.
4. **Run instrumented tests** (`connectedAndroidTest` on an emulator in CI) — the Room `VisualMemoryRepositoryTest`.
5. **Produce the first debug APK** from CI and install/test it on Rakibul's phone: camera permission flow, scanner, translator model download, ARCore availability on his device, Bengali TTS/STT availability.
6. **Decide the targetSdk 36 follow-up** (and the SceneView/Kotlin toolchain question) before any Play release; not needed for a debug APK.
7. **Wire the gaps, in this order**: (a) location capture for memories (needs permission + a decision); (b) on-device translation into `TranslationAgent`; (c) Diagnostics AI-hypothesis call from the Diagnostics screen (currently directs the user to the Assistant); (d) reconcile the two memory stores (`memory_items` vs `visual_memories`); (e) clarify Live Stream Watch / File Understanding — build them or remove the Explore rows.
8. **Later / optional**: MediaPipe fine-grained detection, semantic search (needs a verified embedding path), server-side Bengali OCR via the backend, real 3D reconstruction (needs a provisioned GPU worker — BLOCKED BY EXTERNAL SERVICE until then).
