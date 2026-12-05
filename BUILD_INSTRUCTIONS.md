# BUILD_INSTRUCTIONS.md — REALITY AI

## Prerequisites — as actually used in this project

Verify from the real files, not from the research recommendations (they differ — see "Two stacks" below):

| Item | Version in this project | Where it is pinned |
|---|---|---|
| JDK | **17** | `app/build.gradle.kts` (`JavaVersion.VERSION_17`, `jvmTarget = "17"`); scaffold log says CI uses JDK 17 |
| Android Gradle Plugin | **8.6.1** | `gradle/libs.versions.toml` (`agp = "8.6.1"`; bumped from 8.5.2 on 2026-12-05 because androidx.core 1.16.0 requires AGP 8.6.0+ — CI run 47488374295) |
| Gradle | **8.7** | `gradle/wrapper/gradle-wrapper.properties` (`gradle-8.7-bin.zip`); real wrapper jar + `gradlew`/`gradlew.bat` are in the repo |
| Kotlin | **2.0.21** | `libs.versions.toml` (`kotlin = "2.0.21"`); KSP `2.0.21-1.0.25` |
| Android SDK | compileSdk **35**, targetSdk **35**, minSdk **26** | `app/build.gradle.kts` |
| Python (backend only) | 3.12 | `backend/Dockerfile` (`python:3.12-slim`) |

You also need the Android SDK (command-line tools or Android Studio), with SDK platform 35 and build tools. The SDK location goes in `reality-ai/local.properties` (`sdk.dir=…`) — that file is git-ignored; never commit it.

### Two stacks — do not mix them

`TECHNICAL_RESEARCH.md` (written after the scaffold) recommends a newer stack: AGP 9.5, Kotlin 2.4.21, targetSdk 36, compileSdk 37, SceneView 4.79.0, JDK 21 — because SceneView 4.79.0 ships Java 21 bytecode and needs JVM target 21. **The scaffold deliberately uses the older stack** (AGP 8.6.1 + Kotlin 2.0.21 + SceneView 2.3.0, which pins Filament 1.56.0 / ARCore 1.48.0 / Kotlin 2.0.21). SceneView 4.x is a different API from 2.x. Build this project with **JDK 17** as written. Upgrading to the research stack is a separate, deliberate migration (targetSdk 36 is also a Play requirement — see below), not a drive-by version bump.

### targetSdk 35 vs Play's API 36 mandate

`targetSdk` is **35** in `app/build.gradle.kts`. Research (§0, §13) verified that since 31 Aug 2026 Google Play rejects new apps and updates below API 36 (the one-time extension ended 1 Nov 2026). **This debug APK is not a Play release**, so targetSdk 35 is fine for now — but record it as a follow-up before any Play submission (see DEVELOPMENT_ROADMAP.md).

## Local build (Android)

```bash
cd reality-ai
./gradlew assembleDebug        # debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # release APK/AAB (minify + shrink enabled, proguard-rules.pro)
./gradlew testDebugUnitTest    # JVM unit tests
./gradlew connectedDebugAndroidTest   # instrumented tests — needs a running emulator/device
./gradlew lintDebug            # lint (optional)
```

Notes:
- First run downloads Gradle 8.7 and all dependencies (needs internet).
- Release builds are minified/shrunk (`isMinifyEnabled = true`, `isShrinkResources = true`); debug builds are not.
- No signing config is in the project — a release APK built locally is unsigned unless you add signing. Do not commit keystores (git-ignored: `*.keystore`, `*.jks`).
- **No local build has ever succeeded on the authoring VM** (no Java/Gradle/Android SDK there). The first real compile is the CI build. Known risk points for that build are listed in TESTING_REPORT.md.

## GitHub Actions build

**Status: IMPLEMENTED and GREEN since 2026-12-05.** Workflow: `.github/workflows/android.yml` in https://github.com/mr44253990-del/reality-ai-android — green run **47489959007** (commit `4399ff9`): `assembleDebug` + `testDebugUnitTest` 51/51 pass, debug APK uploaded as artifact `reality-ai-debug-apk`. The workflow:

1. Checks out the repo.
2. Sets up **JDK 17** (`actions/setup-java@v4`, Temurin 17) — **not** JDK 21; the project targets JVM 17 and SceneView 2.3.0 matches Kotlin 2.0.21.
3. Installs SDK platform 35 + build-tools 35.0.0 via the runner's preinstalled cmdline-tools `sdkmanager`. (Do NOT use `android-actions/setup-android@v3` — it runs `sdkmanager tools`, a package that no longer exists; run 47488164071 failed on exactly that.)
4. Runs `./gradlew assembleDebug` (from `reality-ai/`), then `./gradlew testDebugUnitTest`.
5. Uploads the debug APK as an artifact (plus unit-test reports on failure/success).
6. Not yet done: run `connectedDebugAndroidTest` on an emulator (`reactivecircus/android-emulator-runner`) for the instrumented Room test.

## Backend build / run

```bash
cd backend
cp .env.example .env           # add OPENAI_API_KEY for cloud chat (optional)
pip install -r requirements.txt
python -m pytest tests/ -q     # backend tests (author reports 8/8 passing)
uvicorn app.main:app --reload --port 8000
# or with Docker:
docker compose up --build      # builds python:3.12-slim image, serves :8000, loads .env
```

Backend requirements (pinned in `backend/requirements.txt`): `fastapi==0.115.6`, `uvicorn[standard]==0.34.0`, `httpx==0.28.1`, `pydantic==2.10.4`.

## What to do when the build fails

Check, in order: (1) JDK version is 17, not 21; (2) Gradle wrapper 8.7 downloaded correctly; (3) SDK platform 35 installed; (4) the known risk points in TESTING_REPORT.md §4 (SceneView 2.3.0 API surface, icon names, Material3 `menuAnchor()`, security-crypto alpha API, Coil coordinates, Room migrations 1→2→3). Fix in the code, not by silently bumping the toolchain to the research stack.
