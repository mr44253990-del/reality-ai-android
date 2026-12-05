# TESTING_REPORT.md — REALITY AI

## Verdict up front

- **Android: nothing has been verified by running it.** No local build, no unit-test run, and no emulator test has ever executed for this project — the authoring VM has no Java, Gradle, or Android SDK. Every Android test below is a file that exists in the repo; whether it passes is **unknown until CI runs**.
- **Backend: the backend author reports 8/8 pytest tests passing** (second run, after fixing a `.lowercase()`-in-Python bug found on the first run). This docs pass did **not** re-run pytest and states the result as reported, not as its own verification.

## 1. Unit tests found (JVM, `reality-ai/app/src/test/`)

9 files, **55 `@Test` methods** counted by grep. All are plain JUnit 4 tests; several use `kotlinx-coroutines-test` (`runTest`/`runBlocking`).

| File | Tests | What it covers |
|---|---|---|
| `data/SimilarityTest.kt` | 11 | Label Jaccard, histogram cosine, combined 0.6/0.4 score, encode/decode round-trip, malformed-input handling, label diff |
| `data/ColorAnalysisTest.kt` | 5 | Histogram normalisation, red-bin placement, brightness/luminance, empty-pixel and mixed-pixel cases |
| `data/MemoryExportTest.kt` | 3 | JSON export contents; text export says "Last seen", never current location; blank sections omitted |
| `data/knowledge/KnowledgeGraphRepositoryTest.kt` | 4 | Add/search nodes by keyword; edge validation (known relations + existing nodes only); deleting a node deletes its edges; `generateSummary` without a provider says unavailable, never invents one |
| `data/ai/OpenAiCompatibleProviderTest.kt` | 4 | Chat posts a chat-completions request with model/messages/auth header (MockWebServer); tool definitions sent and tool calls parsed; HTTP error → failure, no crash; `buildRequest` never includes the API key in the body |
| `domain/DiagnosticsEngineTest.kt` | 8 | Observations list only ML Kit detections; user symptom recorded as their description; electrical hazard on "wire" label; no hazard when nothing matches; unconfigured → no hypothesis + generic steps; configured status carried without inventing a hypothesis; supplied hypothesis kept verbatim; hazard keywords match OCR text |
| `domain/TranslatorLanguageTest.kt` | 4 | Display names English/deterministic; tags map to ML Kit translate languages; unsupported tag → null; supported list includes English and Bengali |
| `domain/spatial/ArCapabilityTest.kt` | 6 | `classifyAvailabilityName` maps every `ArCoreApk.Availability` value; `distanceBetween` in metres; `formatDistance` cm/m; `projectToScreen` centre + behind-camera null; `describeSupportStatus` never claims depth or LiDAR |
| `domain/agents/AgentOrchestratorTest.kt` | 6 | Keyword routing (translation/memory/measure); sequential run + success reporting; step-limit skip; per-agent timeout instead of hanging; empty result → failed; missing agent → failed, not fake success |

**Total unit: 55 tests.** Run with `./gradlew testDebugUnitTest` (from `reality-ai/`).

Known test risks (from the subagent logs, not verified): `TranslatorLanguageTest` calls `TranslateLanguage.getAllLanguages()` (a static ML Kit map lookup) — it should run on the JVM, but if CI shows it needs the Android runtime, move it to `androidTest` or Robolectric. `MemoryExportTest` asserts on strings only, because `org.json` is a JVM stub and would throw if parsed. Robolectric 4.13 is declared as a test dependency but no Robolectric test file was found in the surveyed tree.

## 2. Instrumented tests found (`reality-ai/app/src/androidTest/`)

| File | Tests | What it covers |
|---|---|---|
| `VisualMemoryRepositoryTest.kt` | 4 | In-memory Room: save round-trips labels/OCR/image; search finds by label keyword; update-note + delete; `saveDocument` stores OCR text as a memory |

**Total instrumented: 4 tests.** Run with `./gradlew connectedDebugAndroidTest` — needs an emulator or device in CI. The vision log flags Room in-memory + Robolectric as a compile-risk area; the spatial log flags the same for the Room test generally.

## 3. Backend tests found (`backend/tests/test_main.py`)

**8 tests**, no real provider key and no network (the file removes `OPENAI_API_KEY` from the environment first):

| Test | Asserts |
|---|---|
| `test_health_ok_and_reports_no_provider` | `GET /health` → 200, `status: ok`, `provider_configured: false` |
| `test_chat_without_key_is_503_not_a_fake_answer` | `POST /chat` without a key → 503 |
| `test_agents_run_without_provider_marks_cloud_agents_unavailable` | "Research black holes" → agent `research`, status `not_available_on_backend` |
| `test_agents_reasoning_works_without_a_provider` | "Plan my day" → agent `reasoning`, status `succeeded` (local plan) |
| `test_agents_on_device_agent_is_honest_about_backend` | "Measure the room" → agent `spatial`, status `not_available_on_backend` |
| `test_reconstruction_job_queue_and_honest_501` | Create job → 201 `QUEUED`; fetch → 200; start → **501** with "not implemented"; no fake mesh |
| `test_reconstruction_unknown_job_is_404` | Unknown job id → 404 |
| `test_websocket_reports_no_provider_instead_of_streaming` | `WS /ws` without a key → `{"type": "error"}` mentioning `OPENAI_API_KEY` |

Run with `python -m pytest tests/ -q` from `backend/`. **Reported result (backend author, spatial log, 2026-12-05): 8 passed on the second run** (first run: 3 failed on Kotlin `.lowercase()` used in Python `agents.py`, fixed to `.lower()`). This docs pass did not re-run the suite — treat "8/8" as reported, not independently verified. A `.pytest_cache` directory exists in the workspace, consistent with a pytest run having happened, but cache files are not proof of a pass.

## 4. What was NOT verified

- **No local Android build on this VM** — no Java/Gradle/Android SDK installed here. Gradle sync, Kotlin compile, Hilt + Room KSP codegen, and all 55 unit + 4 instrumented tests are **unverified until CI runs**.
- **No CI workflow exists** — no `.github/workflows` file in this workspace; no CI run has ever happened for this project.
- **No APK exists** and nothing has run on a real phone: camera flow, permission handling, ML Kit model download, ARCore availability, Bengali TTS/STT, and Ollama-on-device networking are all untested on hardware.
- **No manual / exploratory testing** has been recorded in any log.
- **Backend live-provider behaviour** (a real key against a real provider) has not been tested — all backend tests run keyless by design.

### Highest compile-risk areas (flagged by the implementing subagents, for the first CI run)

1. SceneView 2.3.0 Compose API surface (`Scene`/`ARScene` params, `sessionConfiguration`, `onSessionUpdated`, `rememberNodes`, `loadModelInstanceAsync` callback shape, `ModelNode.scaleToUnits`) — taken from the official migration guide, not compile-verified.
2. Material-icons-extended icon names (`ViewInAr`, `Memory`, `Hub`, `SmartToy`, `LiveTv`).
3. `ExposedDropdownMenuBox` / `menuAnchor()` signature in Material3 1.3 (Compose BOM 2024.09.00).
4. `security-crypto` 1.1.0-alpha06 API surface.
5. Coil 2.7.0 coordinates.
6. Room schema + migrations 1→2→3 validation (hand-written migration SQL vs the entities).
7. Hilt graph completeness (three modules, no duplicate bindings — the scaffold log says a duplicate `AppDatabase` provider was already resolved).
8. `TranslatorLanguageTest` possibly needing the Android runtime (see §1).

## 5. Static checks that were done (without a build)

Per the subagent logs: all XML files parse (Python ElementTree); Gradle/Kotlin brace balance is 0; no `TODO`/`FIXME` in code (only `TextField` placeholder params matched); backend `python -m py_compile` passed. These are sanity checks only — they do not substitute for a compile.
