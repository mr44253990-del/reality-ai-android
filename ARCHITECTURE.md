# ARCHITECTURE.md — REALITY AI

Surveyed from the actual files in `reality-ai/` and `backend/` on 2026-12-05. Anything not found in a file is marked **UNVERIFIED**.

## 1. Stack (as actually used in the project)

| Layer | Choice (from `reality-ai/gradle/libs.versions.toml`, `app/build.gradle.kts`) |
|---|---|
| Language / toolchain | Kotlin 2.0.21, AGP 8.5.2, Gradle 8.7, JVM target 17, JDK 17 (CI) |
| UI | Jetpack Compose (BOM 2024.09.00), Material 3, Navigation Compose 2.7.7 |
| DI | Hilt 2.51.1 (KSP 2.0.21-1.0.25) |
| Local data | Room 2.6.1 (DB v3), Preferences DataStore 1.1.1, security-crypto 1.1.0-alpha06 |
| Camera / vision | CameraX 1.3.4; ML Kit object-detection 17.0.2, image-labeling 17.0.9, text-recognition 16.0.1, translate 17.0.3, language-id 17.0.6 |
| Spatial / 3D | SceneView 2.3.0 (pins Filament 1.56.0, ARCore 1.48.0), ARCore 1.48.0 |
| Network | Retrofit 2.11.0, OkHttp 4.12.0, Gson 2.11.0 |
| Background work | WorkManager 2.10.0 (reminder worker) |
| Images | Coil 2.7.0 |
| Backend | FastAPI 0.115.6, Pydantic 2.10.4, httpx 0.28.1, Uvicorn 0.34.0, Python 3.12 |
| Package / app id | `com.rakibul.realityai`, `minSdk 26`, `targetSdk 35`, `compileSdk 35`, version 1.0.0 (versionCode 1) |

**Deliberate divergence from research:** `TECHNICAL_RESEARCH.md` recommends AGP 9.5 / Kotlin 2.4.21 / targetSdk 36 / compileSdk 37 / SceneView 4.79.0 / JDK 21. The scaffold was written before the research landed and uses the older, mutually compatible set above (AGP 8.5.2 + Kotlin 2.0.21 + SceneView 2.3.0). SceneView 2.3.0 was chosen because it pins Kotlin 2.0.21; SceneView 4.x is a different API and needs JVM target 21. Do not mix the two stacks. See [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md).

**Not in the project:** no MediaPipe dependency was found in the version catalog or `app/build.gradle.kts` (research discusses it as an option only); no OpenCV; no LiteRT direct dependency.

## 2. MVVM + Clean Architecture — module layout

Package root: `com.rakibul.realityai` (`reality-ai/app/src/main/java/com/rakibul/realityai/`).

```
ui/            Compose screens + ViewModels (one package per feature):
               home, scanner, image, memory, history, translator, diagnostics,
               documents, learning, database, spatial, viewer, assistant,
               agents, knowledge, settings, common (CameraPreview, DetectionOverlay),
               theme, components (GlassCard, GlassButton, SectionHeader, …)
domain/        Pure logic, no Android framework where possible:
               agents/        Agent, AgentOrchestrator, 8 agent classes
               diagnostics/   DiagnosticsEngine (observations vs AI hypothesis)
               translation/   TranslatorService (ML Kit translate + language ID)
               spatial/       ArCapability (availability classification, geometry)
               learning/      LearningContent (hand-written cards)
               model/         AppSettings, AiProvider constants
data/          Implementations:
               local/         AppDatabase, SettingsStore, CryptoHelper, SpatialEntities
               memory/        VisualMemory (+ DAO, Repository, ImageStore, MemoryExport)
               vision/        MlKitVisionAnalyzer, VisionModels, ColorAnalysis,
                              Similarity, ScannerContextStore
               ai/            AiProvider (interface), AiProviderFactory,
                              OpenAiCompatibleProvider, AssistantTools
               knowledge/     KnowledgeGraphRepository
               spatial/       SpatialAnchorRepository
di/            Hilt modules (see §5)
navigation/    Routes.kt, NavGraph.kt
RealityAiApp.kt (@HiltAndroidApp), MainActivity.kt (bottom nav + Scaffold)
```

Rules followed in the code: ViewModels own UI state (StateFlow); repositories own Room/IO; domain classes are pure/testable on the JVM; screens never talk to a vendor SDK directly for AI (everything goes through `AiProvider`).

## 3. Data flow — SEE → PERCEIVE → UNDERSTAND → REASON → REMEMBER → ASSIST → ACT

| Stage | What happens | Code |
|---|---|---|
| **SEE** | CameraX `Preview` + `ImageAnalysis` (300 ms throttle, one in-flight analysis) captures frames; gallery pick for stills. | `ui/common/CameraPreview.kt`, `ui/scanner/ScannerViewModel.kt`, `ui/image/` |
| **PERCEIVE** | ML Kit runs concurrently: object detection (stream + single-image clients), image labelling, Latin text recognition. Per-detector failures are isolated and recorded in `VisionAnalysisResult.errors`. Colour histogram (64-bin RGB) computed in pure Kotlin. | `data/vision/MlKitVisionAnalyzer.kt`, `VisionModels.kt`, `ColorAnalysis.kt` |
| **UNDERSTAND** | Labels + OCR + colour summary are combined; similarity to saved memories is label Jaccard + histogram cosine (0.6/0.4) — honestly labelled "label + colour similarity", never a neural embedding. Diagnostics separates CONFIRMED OBSERVATION (ML Kit only) from AI HYPOTHESIS (null unless a provider is configured). | `data/vision/Similarity.kt`, `domain/diagnostics/DiagnosticsEngine.kt` |
| **REASON** | The agent orchestrator routes the task by keyword to the relevant agent(s); the Reasoning agent builds a local step plan (labelled as such, no cloud model). | `domain/agents/AgentOrchestrator.kt`, `Agents.kt` |
| **REMEMBER** | Results are saved to Room (`visual_memories`, `memory_items`, `knowledge_nodes`/`knowledge_edges`); the scanner publishes each result to `ScannerContextStore` so the assistant/agents see the latest camera context. Images are copied to internal storage (`filesDir/memories/`). | `data/memory/*`, `data/vision/ScannerContextStore.kt` |
| **ASSIST** | The AI Assistant chats through the configured provider, with tool definitions offered to the model; the Translator uses ML Kit on-device models; Learning shows hand-written cards. | `data/ai/*`, `ui/assistant/*`, `domain/translation/TranslatorService.kt` |
| **ACT** | Approved local tools only: `saveMemory`, `searchMemory`, `createReminder` (needs explicit confirmation), `exportReport`. No destructive tool exists in the approved set; anything outside it is refused. Reminders run via WorkManager (`ReminderWorker`). | `data/ai/AssistantTools.kt`, `domain/agents/Agents.kt` (AutomationAgent) |

## 4. Room schema — actual entities found

Database: `AppDatabase`, file `reality_ai.db`, **version 3**, `exportSchema = false`. Migrations: `MIGRATION_1_2` (adds `visual_memories`), `MIGRATION_2_3` (adds `spatial_anchors`, `chat_messages`, `knowledge_edges`). Both are registered in `AppModule`. (Note from the vision log: no `fallbackToDestructiveMigration` is set — an unregistered migration would crash on upgrade.)

| Table | Entity file | Columns (key fields) | Notes |
|---|---|---|---|
| `memory_items` | `data/local/AppDatabase.kt` | `id` (PK, String), `title`, `content`, `kind`, `source`, `tags` (comma-separated), `confidence` (Float, -1 = n/a), `createdAt`, `updatedAt` | Scaffold's generic memory store; Home reads it. Separate from `visual_memories` — do not merge without coordination. |
| `knowledge_nodes` | `data/local/AppDatabase.kt` | `id` (PK), `label`, `kind`, `summary`, `relatedIds` (comma-separated), `createdAt` | Nodes of the knowledge graph. |
| `visual_memories` | `data/memory/VisualMemory.kt` | `id` (PK, UUID String), `title`, `description`, `imagePath` (internal storage, nullable), `labels` (JSON array via `VisualMemoryConverters`), `ocrText`, `timestamp` (observation time), `latitude`/`longitude` (nullable Double), `userNote`, `colorHistogram` (64-bin, comma-separated floats), `source` (`scanner`/`gallery`/`document`/`translator`), `confidence` | `latitude`/`longitude` are **always null — location capture is not wired** (no location permission requested). `timestamp` is observation time; UI must say "Last seen …", never current location. |
| `spatial_anchors` | `data/local/SpatialEntities.kt` | `id` (PK), `label`, `x`/`y`/`z` (Float, metres, ARCore world coords), `isManualNote` (Boolean), `createdAt` | Manual notes have position (0,0,0) and carry no measured position; UI says so. |
| `chat_messages` | `data/local/SpatialEntities.kt` | `id` (PK), `role` (`user`/`assistant`/`system`/`tool`), `content`, `toolCallJson` (nullable), `createdAt` | Assistant chat history. |
| `knowledge_edges` | `data/local/SpatialEntities.kt` | `id` (PK), `fromNodeId`, `toNodeId`, `relation` (`IS_A` / `PART_OF` / `FOUND_WITH`, validated in `KnowledgeGraphRepository`), `createdAt` | Directed relations between `knowledge_nodes`. |

DAOs: `MemoryDao`, `KnowledgeDao` (`AppDatabase.kt`), `VisualMemoryDao` (`data/memory/VisualMemoryDao.kt`), `SpatialAnchorDao`, `ChatMessageDao`, `KnowledgeEdgeDao` (`SpatialEntities.kt`). Search is SQL `LIKE` keyword matching (`MemoryDao.search`, `VisualMemoryDao`, `KnowledgeGraphRepository.searchNodes`) — **no FTS5, no vector/embedding search** in the code.

## 5. Dependency injection (Hilt)

All modules `@InstallIn(SingletonComponent::class)`:

- **`di/AppModule.kt`** — provides `AppDatabase` (singleton, with both migrations), `MemoryDao`, `KnowledgeDao`. `SettingsStore` and `CryptoHelper` have `@Inject` constructors and need no provider.
- **`di/VisionModule.kt`** — provides `VisualMemoryDao` and `MlKitVisionAnalyzer` (singleton). Deliberately does not duplicate the database providers.
- **`di/SpatialModule.kt`** — provides `SpatialAnchorDao`, `ChatMessageDao`, `KnowledgeEdgeDao`; `AiProviderSource` (bound to `AiProviderFactory`, singleton); `AgentOrchestrator` (singleton, built from the 8 injected agents in fixed order: vision, spatial, research, diagnostic, translation, memory, reasoning, automation).

Repositories/services with `@Inject` constructors (`VisualMemoryRepository`, `KnowledgeGraphRepository`, `SpatialAnchorRepository`, `TranslatorService`, `ScannerContextStore`, `LocalToolExecutor`, all 8 agents) need no provider.

## 6. Navigation routes

`navigation/Routes.kt` — 7 top-level destinations in the bottom nav (`MainActivity.kt`): `home`, `scanner`, `assistant`, `spatial`, `memory`, `explore`, `settings`. Feature destinations: `image_intelligence`, `translator`, `diagnostics`, `model_viewer`, `document_scanner`, `history`, `learning`, `knowledge_graph`, `agents`, `database`. Parameterised sub-routes in `ui/navigation/VisionRoutes.kt`: `memoryDetail/{memoryId}`, `learning/{label}/{memoryId}` (both with defaults). Start destination is `home`. `NavGraph.kt` wires every route to a real screen; the scaffold's `PendingFeatureScreen` placeholder remains in the file but is no longer used by any route (verified by reading `NavGraph.kt` — all 19 destinations call real screens).

Explore-screen rows that are **not separate destinations**: "Live Stream Watch", "File Understanding", and "Voice Interaction" all navigate to `assistant` — see [DEVELOPMENT_ROADMAP.md](DEVELOPMENT_ROADMAP.md) for their status (UNVERIFIED as standalone features). "Offline Mode", "Privacy and Keys", and "Provider Settings" all navigate to `settings`.

## 7. AI provider abstraction

`data/ai/AiProvider.kt` — interface with one method, `chat(messages, tools): AiChatResult` (`Success(text, toolCalls)` / `Failure(message)`). `ChatMessageData(role, content)`; `AiToolDefinition(name, description, parametersJson)`; `ToolCallRequest(name, argumentsJson)`.

`data/ai/AiProviderFactory.kt` — builds the provider from `SettingsStore`:
- Provider `offline` or the "Offline only" switch on → no provider (`null`).
- OpenAI-compatible / Gemini → need a saved API key; otherwise `null`.
- Ollama → needs no key but needs a base URL.
- Blank base URL / model falls back to documented defaults:

| Provider setting | Default base URL | Default model |
|---|---|---|
| `openai_compatible` | `https://api.openai.com/v1/` | `gpt-4o-mini` |
| `gemini` | `https://generativelanguage.googleapis.com/v1beta/openai/` (Gemini's OpenAI-compatible endpoint) | `gemini-2.0-flash` |
| `ollama` | `http://10.0.2.2:11434/v1/` (Android emulator host loopback) | `llama3.1` |

`data/ai/OpenAiCompatibleProvider.kt` — a single Retrofit/OkHttp implementation serves all three providers (Gemini and Ollama both speak the OpenAI chat-completions shape). It sends the key only as a `Bearer` header; `buildRequest` never puts the key in the body (covered by a unit test). Tool definitions are sent with the request and model-requested tool calls are parsed back; callers execute them locally and show them to the user.

The **backend does not receive the Android key**: `backend/app/provider.py` reads `OPENAI_API_KEY` from its own environment only. The Android app has no backend base-URL setting and no code was found calling the backend — backend use from the app is **UNVERIFIED**.

## 8. Agent orchestrator design

`domain/agents/Agents.kt` + `AgentOrchestrator.kt` (on-device); mirrored in `backend/app/routers/agents.py`.

- `Agent` interface: `role: AgentRole`, `description`, `allowedTools: Set<String>`, `run(AgentInput): AgentOutput`. `AgentInput(task, context: Map<String,String>)`; `AgentOutput(summary, details)`; `AgentStatus`: `RUNNING`, `SUCCEEDED`, `FAILED`, `TIMEOUT`, `SKIPPED`.
- 8 agents (enum `AgentRole`): **Vision** (uses latest `ScannerContextStore` result; reports "no scan yet" honestly when empty), **Spatial** (anchors/distances from `SpatialAnchorRepository`), **Research** (cloud provider; "no provider" when unconfigured), **Diagnostic** (runs `DiagnosticsEngine` rules; AI hypothesis only with a provider), **Translation** (cloud provider — on-device ML Kit translation is **not** wired here), **Memory** (save/search knowledge nodes), **Reasoning** (local step plan only, labelled as such), **Automation** (approved tools only; `createReminder` needs `context["confirmed"] == "true"`).
- `AgentOrchestrator.routeTask(task)`: deterministic keyword routing (e.g. `translat` → Translation, `measure`/`room`/`anchor` → Spatial, `remind`/`export`/`save` → Automation); no match → Reasoning. `runTask`: runs agents **sequentially** (never parallel — shared on-device state), max 8 steps (`DEFAULT_MAX_STEPS`), 60 s per-agent timeout (`DEFAULT_TIMEOUT_MS`); empty results, missing agents, timeouts, and step-limit overflows are reported as `FAILED`/`TIMEOUT`/`SKIPPED`, never faked as success.
- Backend mirror (`backend/app/routers/agents.py`): same keyword routing; `research`/`translation`/`reasoning` can run via the provider; `vision`/`spatial`/`memory`/`diagnostic`/`automation` return `not_available_on_backend` (no camera/database on the server); `reasoning` returns a local plan with no cloud model.

## 9. Backend architecture (FastAPI)

`backend/app/main.py` — FastAPI app, CORS `allow_origins=["*"]` (see [SECURITY.md](SECURITY.md)); routers: `chat`, `agents`, `reconstruction`; `GET /health` (liveness + `provider_configured`); `WS /ws` (streams `{"type":"token"}` chunks, ends `{"type":"done"}`, or `{"type":"error"}` when no provider).

- `backend/app/provider.py` — OpenAI-compatible chat (`chat_once`, `chat_stream` over SSE), key from `OPENAI_API_KEY` env only; no key → `RuntimeError`, surfaced as HTTP 503 by `/chat`.
- `backend/app/store.py` — in-memory `JobStore` (dict + lock, not persisted across restarts).
- `backend/app/routers/reconstruction.py` — `POST /jobs` → 201 `QUEUED`; `GET /jobs/{id}` → status or 404; `POST /jobs/{id}/start` → **501** (no GPU worker provisioned; no fake mesh).
- `backend/Dockerfile` — `python:3.12-slim`, Uvicorn on port 8000; `docker-compose.yml` maps `8000:8000` with `env_file: .env`.

## 10. What is NOT in the architecture (gaps found by survey)

- No CI workflow file (`.github/`) exists in this workspace; no GitHub repo has been created from here.
- No MediaPipe, no vector store, no FTS5, no location service, no backend client in the app.
- Two parallel memory stores (`memory_items` vs `visual_memories`) — intentional per the logs, but a known duplication to reconcile later.
- `TranslatorService` (ML Kit on-device) exists and is used by the Translator screen, but the `TranslationAgent` does not use it — two translation paths that are not connected.
