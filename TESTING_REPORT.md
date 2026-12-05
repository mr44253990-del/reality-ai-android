# TESTING_REPORT.md — REALITY AI

## Verdict up front (updated 2026-12-05 — CI green + emulator test done)

- **Android CI is GREEN.** GitHub Actions run **47489959007** (commit `4399ff9`, `main`) completed with conclusion `success`: `assembleDebug` built the debug APK and **51/51 unit tests passed** (earlier runs failed and were fixed — see §6). The APK was downloaded, verified, and tested on a RunCloud Pixel emulator (Android 16, x86_64): it installs, launches, shows Home, opens the Reality Scanner, runs live on-device ML Kit labelling ("Sky — High confidence · 83%"), and saves a scan to memory ("Saved to memory: Sky").
- **Backend: 8/8 pytest tests pass — independently re-verified** on 2026-12-05 in a fresh venv (`python -m pytest tests/ -q` → `8 passed`). No longer "reported only".
- **Known bugs found by the emulator test (honest):** (1) Home's "Memory — 0 saved" count and "Recent memories" never update after a save — Home reads the stale `memory_items` table while the Scanner writes `visual_memories` (see §6.4). (2) One unexplained app-process death during the first save attempt (not reproduced on retry; save then worked). (3) Minor UI clipping on the Scanner screen (see §6.3). Nothing else in this report is claimed beyond what CI and the emulator actually showed.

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

## 4. What was NOT verified (updated 2026-12-05)

- **No local Android build on this VM** — no Java/Gradle/Android SDK installed here. All Android verification is via GitHub Actions CI (see §6).
- **Instrumented tests (4) have NOT run** — CI only runs `testDebugUnitTest`; `connectedDebugAndroidTest` needs an emulator in CI and is not wired into the workflow yet.
- **No test on a real phone**: camera flow on real hardware, ML Kit model download, ARCore availability on a real device, Bengali TTS/STT, and Ollama-on-device networking are all untested on hardware. The emulator's camera feed is black, so object detection was only proven on black frames (labels "Sky"/"Monochrome" at 83%).
- **Backend live-provider behaviour** (a real key against a real provider) has not been tested — all backend tests run keyless by design.
- **Cloud AI assistant, translation model download, AR/3D viewer, and the 8-agent workspace were not exercised on the emulator** — only Home → Scanner → save was tapped through. Everything else is compile-verified + unit-tested, not device-verified.

### Compile-risk areas — resolved by CI (2026-12-05)

1. ~~SceneView 2.3.0 `ModelNode.scaleToUnits`~~ — does NOT exist as a property in 2.3.0 (verified against the 2.3.0 sources on Maven Central); it is a constructor parameter, live resize uses `scaleToUnitCube()`. Fixed.
2. Material-icons-extended icon names — compile fine.
3. ~~`ExposedDropdownMenu` / `menuAnchor()`~~ — do NOT resolve against Material3 from Compose BOM 2024.09.00; both dropdowns rewritten with stable `DropdownMenu`. Fixed.
4. `security-crypto` 1.1.0-alpha06 — compiles.
5. Coil 2.7.0 — compiles.
6. Room migrations 1→2→3 — compile + unit tests pass; instrumented Room test still unrun.
7. Hilt graph — compiles; no duplicate-binding error in CI.
8. ~~`TranslatorLanguageTest` needing Android runtime~~ — confirmed: ML Kit clients threw `MlKitContext has not been initialized` in JVM tests; fixed by lazy client creation (see §6).

## 5. Static checks that were done (without a build)

Per the subagent logs: all XML files parse (Python ElementTree); Gradle/Kotlin brace balance is 0; no `TODO`/`FIXME` in code (only `TextField` placeholder params matched); backend `python -m py_compile` passed. These are sanity checks only — they do not substitute for a compile.

## 6. CI results — GitHub Actions (2026-12-05, all verified, nothing faked)

Repo: https://github.com/mr44253990-del/reality-ai-android — workflow `.github/workflows/android.yml` (JDK 17 Temurin, Gradle wrapper validation, `assembleDebug`, `testDebugUnitTest`, debug APK artifact). Stack actually built with: **AGP 8.6.1** (bumped from 8.5.2, see below), Gradle 8.7, Kotlin 2.0.21, compileSdk/targetSdk 35, minSdk 26, SceneView 2.3.0.

| Run | Commit | Result | Root cause / fix |
|---|---|---|---|
| 47488164071 | `14a51ef` | failure | `android-actions/setup-android@v3` runs `sdkmanager tools`, a package that no longer exists. Workflow changed to install `platforms;android-35` + `build-tools;35.0.0` via the runner's preinstalled cmdline-tools sdkmanager. |
| 47488221614 | `3077157` | failure | `app/build.gradle.kts:84` — `libs.mlkit.object.detection`: `object` is a Kotlin keyword. Catalog alias renamed to `mlkit-objectdetection` (artifact unchanged). |
| 47488374295 | `dbbc176` | failure | `:app:checkDebugAarMetadata` — `androidx.core:core(-ktx):1.16.0` requires AGP 8.6.0+. AGP bumped 8.5.2 → **8.6.1** (Gradle stays 8.7, JDK 17, Kotlin 2.0.21, SceneView 2.3.0 unchanged). |
| 47488566609 | `7daff22` | failure | 12 Kotlin compile errors: `AiProvider` name collision (domain config object shadowed the `data.ai` interface — fixed with an import alias; also fixed `AssistantViewModel.provider.chat()`), TTS self-reference in `AssistantScreen`, missing `kotlinx.coroutines.cancel` import, experimental `stickyHeader`, `ExposedDropdownMenu`/`menuAnchor` unresolvable, SceneView `scaleToUnits` is a constructor parameter not a property (verified against 2.3.0 sources). |
| 47489034132 | `9467377` | failure | **APK compiled.** 51 tests ran, 6 failed: ML Kit clients constructed in `TranslatorService` threw `MlKitContext has not been initialized` (fixed: lazy creation); `MemoryExport.toJson` used `org.json` (JVM stub — fixed: hand-built JSON); text export said "last seen" lowercase vs the test's "Last seen" (fixed). |
| 47489586672 | `a4980da` | failure | 50/51. Last failure: `displayNameFor("bn")` returned "Bangla" on the CI JDK vs "Bengali" on Android. Fixed with a curated English-names map in `TranslatorService` (Locale fallback), so the picker is deterministic across devices. |
| **47489959007** | **`4399ff9`** | **success** | **`assembleDebug` + `testDebugUnitTest`: 51/51 unit tests pass.** |

### 6.1 The APK (from run 47489959007)

- Artifact: `reality-ai-debug-apk` → `app-debug.apk`, downloaded to `hidden_files/apk/app-debug.apk` in the goal workspace.
- Size: **212,430,060 bytes (~203 MB)** — large because it bundles ML Kit native libs, Filament/SceneView, and ARCore for all 4 ABIs (arm64-v8a, armeabi-v7a, x86, x86_64). A per-ABI split or App Bundle would shrink installs; not done in v1.
- File SHA-256: `7f769483645b5b09a07925dcdc25c7ae55df0403ea779619a2978c618b916f01`
- Signing: **DEBUG certificate, verified by parsing the APK Signature Scheme v2 block** (no v1 `.RSA` file exists in this APK) — subject/issuer `CN = Android Debug, O = Android, C = US`, valid 2026-12-05 → 2056-11-27.
  - Cert SHA-256 fingerprint: `9D:3C:DD:DD:62:59:26:C1:CF:A9:01:46:95:AA:B9:C8:1B:EC:FF:2A:7C:9C:7F:11:5A:6E:9A:21:D6:BC:D7:3F`
  - Cert SHA-1 fingerprint: `31:18:FF:B9:89:D8:AE:0B:D4:C8:A6:37:B8:37:D0:0F:E7:1E:62:7F`
  - Label: **debug preview, fresh install only** — no release signing secret exists for this repo; it cannot update over a release-signed install (brand-new app, so first install is fine).
- Package: `com.rakibul.realityai`, version 1.0.0 (versionCode 1), minSdk 26, targetSdk 35.

### 6.2 RunCloud emulator test (2026-12-05, Pixel emulator, Android 16, x86_64)

- Session `09e107f2-8f6a-4630-848f-e2fd3b37969e`, created with `--install app-debug.apk`; cost ≈ **$0.06** (RunCloud balance $3.57 → $3.51). Session released after the test.
- **Install: OK** (all 4 ABIs present, x86_64 included). **Launch: OK** (`launch-app` returned `ok: true`; accessibility tree 57 nodes, package `com.rakibul.realityai` in foreground).
- **Home renders correctly** (screenshot `hidden_files/runcloud-home.png`): "Reality AI" hero, Reality Scanner card with "Start scanning", Assistant / Spatial / Memory (0 saved) / Explore (All 20 features) cards, "Recent memories" empty state, 7-item bottom nav (Home, Scanner, Assistant, Spatial, Memory, Explore, Settings). Light theme (emulator default).
- **Scanner works** (screenshot `hidden_files/runcloud-scanner2.png`): navigated via bottom nav after granting camera permission; CameraX preview bound (black — the emulator's virtual camera has no feed, expected); **live ML Kit image labelling ran on-device: "Sky — High confidence · 83%", "Monochrome — High …"**; "Capture & save" / "Save this view" buttons present; "Works fully offline with bundled on-device models."
- **Save works** (screenshot `hidden_files/runcloud-repro.png`): tapping "Save this view" showed **"Saved to memory: Sky"** — `VisualMemoryRepository.saveAnalysis` completed and returned an id, i.e. the Room insert succeeded.
- **No crash in logcat during the successful save run** (no FATAL / AndroidRuntime lines for the app).

### 6.3 Bugs found on the emulator (honest, with evidence)

1. **Home memory count is disconnected (confirmed, reproducible).** After the verified save, relaunching shows Home still at "Memory — 0 saved" / "No memories yet". Root cause in code: `HomeViewModel` reads `MemoryDao` (table `memory_items`, never written to) while the Scanner writes `VisualMemoryDao` (table `visual_memories`). The Memory/History screens read `VisualMemory` (the correct store), so only Home's count + recent list are wrong. Fix: make `HomeViewModel` read `VisualMemoryDao` (or unify the two tables). **Not fixed in this build.**
2. **One unexplained app-process death (not reproduced).** During the FIRST save attempt (~06:48:14 UTC) logcat showed the app process dying ("no app thread", `DeadObjectException`, camera "Broken pipe") and the app relaunched to Home; the save did not complete. The FATAL stack trace had already scrolled out of the retained log, so no root cause could be read. The exact same tap retried minutes later worked ("Saved to memory: Sky", no crash). Treat as a transient emulator/camera issue until it reproduces — do not claim the save path is crash-free.
3. **Minor Scanner UI clipping (screenshots):** the "Reality Scanner / On-device detection…" subtitle is clipped by the preview top edge; the label-chip row overflows the right screen edge ("Monochrome" chip cut off); the bottom-nav "Scanner" label wraps to two lines ("Scanne r"). Cosmetic; needs a layout pass.
4. **First "Start scanning" tap did nothing** (tap at the hero button left Home unchanged); navigation worked via the bottom-nav camera icon. Possibly a missed tap rather than an app bug — not proven either way; needs a retest.

### 6.4 Feature status after CI + emulator (nothing marked IMPLEMENTED without evidence)

| Feature | Status |
|---|---|
| App installs, launches, Home renders | **IMPLEMENTED** (emulator-verified) |
| Live CameraX scanner + ML Kit image labelling + confidence | **IMPLEMENTED** (emulator-verified on black frames) |
| Save scan to visual memory (Room) | **IMPLEMENTED** (save confirmed on-device) |
| Home memory count / recent memories | **NOT IMPLEMENTED** (reads the wrong table — bug §6.3.1) |
| OCR, object detection, translation, diagnostics, assistant, agents, AR, 3D viewer, knowledge graph | **PARTIALLY IMPLEMENTED** (code written, compiles, unit-tested; NOT exercised on a device) |
| 3D reconstruction | **NOT IMPLEMENTED** (backend returns 501 queue-only, by design — no fake mesh) |
| Instrumented Room tests | **NOT IMPLEMENTED** (not wired into CI) |
| Release-signed APK / Play targetSdk 36 | **NOT IMPLEMENTED** (debug APK only; targetSdk 35; no signing secret) |
