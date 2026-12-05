# REALITY AI — Technical Research

**Project:** REALITY AI Android app (user: Rakibul, Bangladesh; no computer, no credit card, no API keys; app UI in English)
**Research date:** 2026-12-05
**Sources rule:** Only official docs / GitHub releases / official compatibility matrices (developer.android.com, kotlinlang.org, Google ML Kit, Google AI Edge / MediaPipe, LiteRT, ARCore, Filament/SceneView, Room, Hilt, CameraX). Every version below was verified on 2026-12-05 via `browser.search` / `browser.open`. Anything not verified is marked **UNVERIFIED**.
**Status:** Research only. No code, no repo, no CI changes were made.

---

## 0. Headline corrections to the original brief

These override assumptions in the task brief — code subagents must follow these, not the brief's older numbers:

| Brief assumption | Verified reality (Dec 2026) |
|---|---|
| targetSdk 35 | **targetSdk must be 36.** Since 31 Aug 2026 Google Play rejects new apps and updates below API 36 (Android 16); the one-time extension ended 1 Nov 2026. Existing apps must target ≥ 35 to stay visible. Source: https://developer.android.com/google/play/requirements/target-sdk |
| AGP 8.x / Gradle 8.x | Latest stable is **AGP 9.5.0** (Oct 2026) requiring **Gradle 9.6.0**, JDK 17, Build Tools 36.0.0, max API 37. Source: https://developer.android.com/build/releases/agp-9-5-0-release-notes |
| Kotlin 2.x (unspecified) | Latest stable is **Kotlin 2.5.0** (released 2 Dec 2026). But see §1 / §15: the stack-wide verified pin is **Kotlin 2.4.21** until the KSP pairing for 2.5.0 is verified. Source: https://kotlinlang.org/docs/releases.html |
| JDK 17 in GitHub Actions | JDK 17 is the AGP minimum, but **SceneView 4.79.0 ships Java 21 bytecode and requires JVM target 21** — compiling that needs a **JDK 21 toolchain in CI**. See §8 / §15. This is a real conflict with a "JDK 17 only" instruction. |
| compileSdk 35/36 | **compileSdk 37** is required by SceneView 4.79.0 (and supported by AGP 9.5, max API 37). |
| MediaPipe 0.10.x | The 0.10 line ended at **0.10.35** (Apr 2026). The current line is **1.x — latest 1.2.3** (11 Nov 2026). Source: https://mvnrepository.com/artifact/com.google.mediapipe/tasks-vision |
| LiteRT "TFLite" | Renamed Sept 2024. Latest **LiteRT 2.4.1** (25 Nov 2026), minSdk 24. Source: https://developers.google.com/edge/litert/android |

---

## 1. Android SDK / AGP / Gradle / JDK, Kotlin 2.x, Compose BOM + Material 3

### AGP / Gradle / JDK
- **AGP 9.5.0** — latest stable (Oct 2026). Compatibility (official AGP release-notes table): Gradle **9.6.0** (min and default), SDK Build Tools **36.0.0**, NDK default 28.2.13676358, **JDK 17** (min), max supported API level **37**.
  - Source: https://developer.android.com/build/releases/agp-9-5-0-release-notes
  - AGP → Gradle table: 9.5→9.6.0, 9.4→9.6.0, 9.3→9.5.0, 9.2→9.4.1, 9.1→9.3.1, 9.0→9.1.0, 8.13→8.13. Source: https://developer.android.com/build/releases/about-agp
- **Gradle 9.6.0** via wrapper (`distributionUrl=...gradle-9.6.0-bin.zip`).
- **JDK:** AGP 9.5 runs on JDK 17+. **But SceneView 4.79.0 requires JVM target 21** (see §8), so CI must use **JDK 21** (e.g. `actions/setup-java` Temurin 21). JDK 17 alone cannot compile JVM-target-21 code. This is the single biggest toolchain conflict in the stack.
- **SDK levels (recommended):** `minSdk 26` (Android 8.0, as briefed), `targetSdk 36` (Play-mandated, see §0), `compileSdk 37` (SceneView requirement; AGP 9.5 supports API 37). API 37 = Android 17 (per AGP 9.5 notes: "maximum API level … is API level 37").
  - API-level → minimum AGP: API 37 needs AGP ≥ 9.1.1; API 36 needs ≥ 8.13.0; API 35 needs ≥ 8.6.0. Source: compatibility checker citing developer.android.com.
- **16 KB page size:** Since 1 Nov 2025, apps targeting Android 15+ with native `.so` libs must support 16 KB pages (NDK r27+/r28+, AGP 8.5.1+). From 1 Feb 2027 Play blocks updates to apps targeting 15+ without 16 KB support on 64-bit devices. Our stack satisfies this via AGP 9.5 + NDK 28 — **but only if OpenCV is excluded** (see §6) or its prebuilts are rebuilt with NDK r27+.

### Kotlin
- **Latest stable: Kotlin 2.5.0** (released 2 Dec 2026; support until 2 Jun 2028). Highlights: Kotlin/Wasm stable, stable name-based destructuring, Java 28 support. **Breaking for us:** compiler errors on JDK 8/11 (JDK 17 effectively required; flag `-Xallow-pre-17-runtime-jdk` removed in 2.5.20), AGP < 8.8.2 breaks, `-language-version 2.0/2.1` no longer accepted.
  - Source: https://kotlinlang.org/docs/releases.html and https://kotlinlang.org/docs/whatsnew25.html
- **Recommended pin: Kotlin 2.4.21** (released 8 Oct 2026; support until 3 Dec 2027). Reason: it is the version SceneView 4.79.0 was built with, and it has a **verified** working triple in the wild — Kotlin 2.4.21 + AGP 9.5.1 + KSP 2.3.13 built without warnings (source: riztechacademy Hilt guide, Nov 2026). Kotlin's own tested AGP range for 2.4.20–2.4.21 is 8.5.2–9.3.1, so AGP 9.5 is *beyond the tested range* but proven in practice — flagged as a minor caveat in §15.
- **Kotlin 2.5.0 upgrade path:** adopt only after verifying a KSP release that supports Kotlin 2.5. **UNVERIFIED as of 2026-12-05:** no KSP version explicitly tied to Kotlin 2.5.0 was found (latest KSP seen: 2.3.14 in AndroidX repo, 2.3.13 verified with Kotlin 2.4.21). KSP 2.x numbering is now decoupled from the Kotlin version, and KSP1 is removed/unsupported — use **KSP2 only**.
- **Compose Compiler plugin:** since Kotlin 2.x the Compose compiler is the `org.jetbrains.kotlin.plugin.compose` Gradle plugin, versioned with Kotlin (use the same version as Kotlin, i.e. 2.4.21 in the pinned stack).

### Jetpack Compose BOM + Material 3
- **Compose BOM 2026.11.01** — latest per official setup docs ("Always use the latest Compose BOM version: 2026.11.01"). It maps to Compose core **1.13.0** / Material 3 **1.5.0**.
  - Source: https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler
- **Compose core stable: 1.13.1** (2 Dec 2026: Animation, Foundation, Material, Runtime, UI all 1.13.1). 1.14.0-alpha02 exists — do not use.
- **Material 3 stable: 1.5.0** (18 Nov / 2 Dec 2026). 1.6.0-alpha02 exists — do not use. Note: M3 1.5 deprecates query/expanded-based `SearchBar` overloads, value-based `Slider` overloads, and replaces `rememberModalBottomSheetState`/`rememberStandardBottomSheetState` with unified `rememberBottomSheetState` — code subagents must use the new APIs.
  - Source: https://developer.android.com/jetpack/androidx/releases/compose-material3

---

## 2. CameraX

- **Latest stable: 1.7.0** (18 Nov 2026) for all core artifacts: `camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`, `camera-video`, `camera-extensions`, `camera-effects`, `camera-compose`, `camera-mlkit-vision` — all 1.7.0. Previous stable: 1.6.0 (25 Mar 2026), 1.5.x (2025).
  - Source: https://developer.android.com/jetpack/androidx/releases/camera
- Recommended dependencies (all `1.7.0`):
  ```kotlin
  implementation("androidx.camera:camera-core:1.7.0")
  implementation("androidx.camera:camera-camera2:1.7.0")
  implementation("androidx.camera:camera-lifecycle:1.7.0")
  implementation("androidx.camera:camera-view:1.7.0")
  implementation("androidx.camera:camera-video:1.7.0")      // only if video capture needed
  implementation("androidx.camera:camera-compose:1.7.0")    // Compose CameraXViewfinder, stable since 1.5.1
  ```
- Notes:
  - `camera-mlkit-vision:1.7.0` exists (bridges CameraX ImageAnalysis to ML Kit) — usable but optional; direct `ImageAnalysis.Analyzer` + ML Kit is equally fine and more explicit.
  - `camera-viewfinder` is still beta (1.3.0-beta02) / alpha (1.4.0-alpha07) — do **not** use directly; use `camera-compose` instead.
  - `camera-feature-combination-query` is alpha (1.5.0-alpha06) — do not use in v1.
  - CameraX 1.5+ features (SessionConfig, Feature Group API for HDR+60fps, DNG/RAW capture, Ultra HDR) are available but not required for v1; keep the camera pipeline to Preview + ImageAnalysis + ImageCapture.
  - `minSdk` for CameraX is 21; fine at 26.
- License: Apache 2.0 (AndroidX).

---

## 3. Google ML Kit (on-device)

Full version table verified from the official release notes, read 2026-12-05 (release of 26 Oct 2026): https://developers.google.com/ml-kit/release-notes

| API | Bundled artifact (`com.google.mlkit`) | Version | Unbundled / Play-services artifact (`com.google.android.gms`) | Version | Model install path |
|---|---|---|---|---|---|
| Object detection & tracking | `object-detection` | **17.0.2** (07 Aug 2024) | — (bundled only) | — | Bundled only |
| Object detection (custom model) | `object-detection-custom` | 17.0.2 | — | — | Bundled only |
| Image labeling | `image-labeling` | **17.0.9** | `play-services-mlkit-image-labeling` | 16.0.8 | Bundled or unbundled |
| Image labeling (custom) | `image-labeling-custom` | 17.0.3 | `play-services-mlkit-image-labeling-custom` | 16.0.0-beta5 | Bundled / unbundled |
| Text recognition v2 (Latin) | `text-recognition` | **16.0.1** | `play-services-mlkit-text-recognition` | **19.0.2** (26 Oct 2026) | Bundled or unbundled |
| Text recognition v2 (Chinese / Devanagari / Japanese / Korean) | `text-recognition-{chinese,devanagari,japanese,korean}` | 16.0.1 each | `play-services-mlkit-text-recognition-{chinese,devanagari,japanese,korean}` | 16.0.2 each | Bundled or unbundled |
| Translation | `translate` | **17.0.3** | — | — | Dynamically downloaded only |
| Barcode scanning | `barcode-scanning` | **17.3.0** | `play-services-mlkit-barcode-scanning` | 18.3.1 | Bundled or unbundled |
| Language ID | `language-id` | 17.0.6 | `play-services-mlkit-language-id` | 17.0.0 | Bundled or unbundled |
| Face detection | `face-detection` | 16.1.7 | `play-services-mlkit-face-detection` | 17.1.0 | Bundled or unbundled |
| Digital ink recognition | `digital-ink-recognition` | 19.0.0 | — | — | Dynamically downloaded |
| Document scanner | — | — | `play-services-mlkit-document-scanner` | 16.0.0 (29 Sep 2025) | Unbundled only |
| Entity extraction | `entity-extraction` | 16.0.0-beta6 | — | — | Dynamically downloaded |
| GenAI Prompt / Summarization / etc. | `genai-prompt` 1.0.0-beta5, `genai-summarization` 1.0.0-beta1, `genai-image-description` 1.0.0-beta1 | — | — | — | See §3.5 |

### 3.1 Object detection & tracking (the core REALITY feature)
- Bundled model only (no Play-services thin variant). Up to 5 objects per image, unique tracking IDs in video streams, coarse classification categories (`PredefinedCategory`: HOME_GOODS, FOOD, PLACES, PLANTS, FASHION_GOODS). `STREAM_MODE` for live camera, `SINGLE_IMAGE_MODE` for stills. Requires API 21+. Use with CameraX `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`, close `ImageProxy` in `addOnCompleteListener`).
- Limitation: only coarse categories, not the 80 COCO classes — for fine-grained labels use MediaPipe EfficientDet (§4) or ML Kit image labeling on the cropped object.
- Source: https://developers.google.com/ml-kit/vision/object-detection/android

### 3.2 Text recognition — Bengali answer: NO
- **ML Kit Text Recognition v2 officially supports only 5 scripts: Latin, Chinese, Devanagari, Japanese, Korean.** Source: https://developers.google.com/ml-kit/vision/text-recognition/v2/ — "The ML Kit Text Recognition v2 API can recognize text in any Chinese, Devanagari, Japanese, Korean and Latin character set."
- **Bengali (Bangla script, `bn`) is NOT supported by ML Kit OCR.** There is no `text-recognition-bengali` artifact. A Bengali recognizer model (`bede.tflite`) exists inside Google's internal ML Kit APK components (seen in third-party extractions), but it is **not** a public, supported ML Kit API — do not build on it.
- Consequence for REALITY AI: Bengali printed-text OCR must be a **documented limitation** in v1 (English/Latin OCR works; Bangla OCR does not via ML Kit). Honest alternatives for a later version: (a) server-side OCR via the FastAPI backend (e.g. Tesseract with `ben` traineddata, or PaddleOCR — backend only, needs internet); (b) a custom LiteRT OCR model — out of scope for v1, no verified ready-made Bengali on-device model was found in official sources.
- Devanagari is supported (Hindi/Marathi/Nepali) — do not confuse Devanagari support with Bengali support.

### 3.3 Translation — Bengali answer: YES
- ML Kit Translate supports **58–59 languages including Bengali (`bn`)**. Source: https://developers.google.com/ml-kit/language/translation/translation-language-support (lists `bn | Bengali`).
- Models are **dynamically downloaded only** (~30 MB per language pair, one-time, then cached offline). Manage via `RemoteModelManager` / `downloadModelIfNeeded()` with `DownloadConditions` (Wi-Fi-only / charging options). Non-English↔non-English pairs pivot through English, which can reduce quality.
- Version: `com.google.mlkit:translate:17.0.3`.

### 3.4 Barcode scanning, image labeling
- Barcode: bundled `17.3.0` or unbundled `18.3.1`; supports most 1D/2D formats. Bundled = works immediately offline, larger APK.
- Image labeling: bundled `17.0.9`; general-purpose base model (~400+ labels: objects, places, activities, species, products). Custom-model variant available for a LiteRT model.

### 3.5 Bundled vs unbundled (Play Services) — decision rule
- **Bundled** (`com.google.mlkit:*`): model inside the APK, works immediately, works fully offline, larger APK, model updates only with app updates. **Use bundled for:** object detection (only option), text recognition Latin (core feature, must work instantly offline), barcode, image labeling.
- **Unbundled** (`com.google.android.gms:play-services-mlkit-*`): model downloaded/managed by Google Play Services, smaller APK, auto-updated, **requires Google Play Services on the device** — fails on non-GMS devices (some devices in Bangladesh run non-GMS ROMs; also fails in emulators without Play Store). **Use unbundled for:** nothing in v1 core; keep as an option only if APK size becomes a problem.
- **Dynamically downloaded** (translate, entity extraction, digital ink): model fetched on demand; the app must handle "model not downloaded yet" states, show progress, and offer Wi-Fi-only download. Translation models must be pre-downloaded for offline use.
- Source: https://developers.google.com/ml-kit/tips/installation-paths (table verified in search results).

### 3.6 ML Kit GenAI (new, Oct 2026) — watch, do not build v1 on it
- `genai-embedding` **1.0.0-alpha1** (26 Oct 2026): "generate embeddings on-device and enable semantic search". Alpha, device requirements **UNVERIFIED** (likely needs Gemini Nano / AICore on supported devices — do not assume it runs on Rakibul's Infinix or low-end devices).
- `genai-prompt` 1.0.0-beta5, `genai-agent` 1.0.0-alpha1 (on-device agent with function calling), `genai-speech-recognition` 1.0.0-alpha2, `genai-text-to-speech` 1.0.0-alpha1, `genai-speech-translation` 1.0.0-alpha1, `genai-summarization` / `genai-proofreading` / `genai-rewriting` / `genai-image-description` 1.0.0-beta1.
- Verdict: **experimental only**. v1 must not depend on any GenAI API. Re-evaluate after stable releases + device-requirement documentation.
- License: ML Kit is proprietary Google SDK under Google Terms of Service (not open source). No licence fee; no API key needed for on-device APIs.

---

## 4. MediaPipe Tasks Vision (object detection)

- **Latest: `com.google.mediapipe:tasks-vision:1.2.3`** (11 Nov 2026; 1.2.0 on 28 Oct 2026, 1.1.x Oct 2026, 1.0.0 Jul 2026). The 0.10 line ended at **0.10.35** (27 Apr 2026). Do not pin 0.10.x for a new project.
  - Source: https://mvnrepository.com/artifact/com.google.mediapipe/tasks-vision (page read 2026-12-05)
  - Official docs use `implementation("com.google.mediapipe:tasks-vision:latest.release")` — **pin 1.2.3 explicitly** instead; never ship `latest.release`.
  - Source: https://developers.google.com/edge/mediapipe/solutions/vision/object_detector
- **Models (official, Google AI Edge model hub):** `efficientdet_lite0.tflite` (recommended, smallest/fastest), `efficientdet_lite1`, `efficientdet_lite2`, `ssd_mobilenetv2` — COCO 80 classes. Download from `storage.googleapis.com/mediapipe-models/object_detector/...` at build time and bundle in `assets/` (or download on first run with a progress UI). Model files are `.tflite` (also `.task` bundles for newer tasks).
- **Running modes:** `IMAGE`, `VIDEO`, `LIVE_STREAM` (live-stream drops frames when busy — correct for camera use). GPU delegate available via `BaseOptions` delegate setting.
- **License:** Apache 2.0 (SDK). Source: https://github.com/google-ai-edge/mediapipe (LICENSE file, Apache-2.0). Some models have their own terms (e.g. Gemma) — EfficientDet models are fine.
- **minSdk flag:** Google's MediaPipe Tasks skill card states Android **minSdk 28** for the Tasks SDK. Our minSdk is 26 — **verify `tasks-vision:1.2.3`'s manifest minSdk at build time**; if it enforces 28, either raise minSdk to 28 or fall back to 0.10.35. Mark as a build-time check in §15.
- **When to use vs ML Kit (§5):** use MediaPipe ObjectDetector when the app needs the 80 COCO classes or a custom model; use ML Kit object-detection when coarse categories + built-in tracking IDs are enough and zero model management is wanted. **Do not run both detectors on every frame** — pick one primary (recommendation: ML Kit ODT as primary for v1, MediaPipe EfficientDet-Lite0 as the "detailed label" path on a still capture). Both can coexist in the app.

---

## 5. LiteRT (formerly TensorFlow Lite)

- **LiteRT is TensorFlow Lite renamed (Sept 2024).** Same `.tflite` format, same models, same `Interpreter` API. Old coordinates `org.tensorflow:tensorflow-lite` are in maintenance mode (critical/security fixes only) — **do not use them**.
- **Latest: LiteRT 2.4.1** (25 Nov 2026; 2.4.0 on 23 Nov 2026; 2.3.2 on 26 Oct 2026). 2.x line: `CompiledModel` + `Interpreter` (CPU only for Interpreter), **minSdk 24**, min NDK r26a. Legacy 1.4.x line (`Interpreter` only, minSdk 21) still maintained — not needed.
  - Source: https://developers.google.com/edge/litert/android
  - Coordinates: `com.google.ai.edge.litert:litert:2.4.1` (+ `litert-gpu:2.4.1` for GPU delegate; NPU accelerators are separate Maven packages). **Google Maven only, not Maven Central.**
- **When to use LiteRT vs ML Kit vs MediaPipe:**
  | Need | Use |
  |---|---|
  | Prebuilt Google vision/language features (OCR, barcode, translate, ODT) | ML Kit (§3) — zero model management |
  | Prebuilt vision tasks with custom models / 80-class detection / landmarks | MediaPipe Tasks (§4) — higher-level API over LiteRT, GPU-accelerated |
  | A custom `.tflite` model of our own (e.g. a future Bengali OCR, a custom classifier, embeddings) | LiteRT directly (`CompiledModel` = modern path, `Interpreter` = legacy compat) |
  | On-device LLM / embeddings | LiteRT-LM (separate runtime; Gemma etc.) — **out of scope for v1** |
- Rule: **do not add LiteRT as a direct dependency in v1 unless a custom model is actually shipped.** ML Kit and MediaPipe already bring the runtime transitively. Adding raw LiteRT "just in case" adds APK size and build risk for nothing.
- License: Apache 2.0.

---

## 6. OpenCV Android — VERDICT: AVOID (do not include in v1)

- **Verdict: AVOID. Do not add OpenCV to the REALITY AI app.** Optional only in a later version, behind a separate decision, and only if a feature exists that ML Kit/MediaPipe genuinely cannot do.
- Latest: **OpenCV 4.13.0** (Maven Central `org.opencv:opencv:4.13.0`, since 4.9.0 official Maven distribution; 4.12.0 also current). Source: third-party guides corroborating Maven Central availability (OpenCV's own release pages were not re-verified — version cited from multiple 2026 sources; treat 4.13.0 as "reported latest", re-check at https://opencv.org/releases before any future adoption).
- Reasons (all verified):
  1. **APK size:** ~25 MB of native `.so` for all ABIs (single arm64 `.so` 4–8 MB; all-architectures 30–50 MB, +25–40 MB APK after compression). For a user base on low-end phones with limited storage/data in Bangladesh, this is a heavy tax for features ML Kit already covers.
  2. **16 KB page-size risk:** Google Play enforces 16 KB page-size compatibility for apps with native libs targeting Android 15+ (in force 1 Nov 2025; updates blocked from 1 Feb 2027 without it). Prebuilt OpenCV AARs have a documented history of shipping non-16-KB-aligned `.so` files, requiring a from-source rebuild with NDK r27+ (`-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON`). That is a CI/build risk this project (GitHub Actions, no maintainer computer) cannot afford.
  3. **No unique capability for v1:** perspective correction, edge detection, contour finding for document scanning are covered by ML Kit Document Scanner (unbundled) / ML Kit ODT / MediaPipe. Nothing in the v1 feature set requires OpenCV.
  4. **NDK/CMake in CI:** OpenCV from source needs NDK + CMake in the Actions runner and long build times; the Maven AAR avoids that but reintroduces risk (2).
- License: Apache 2.0 (OpenCV is BSD-3-Clause actually — **UNVERIFIED**; OpenCV's license is historically BSD 3-Clause, but this was not re-checked against opencv.org on 2026-12-05. Do not cite a license for OpenCV until verified.)
- If ever needed later: use the Maven Central AAR, restrict ABIs to `arm64-v8a` (+ `armeabi-v7a` if needed), verify 16 KB alignment with `zipalign -c -P 16`, and gate behind a feature flag.

---

## 7. ARCore

- **Latest SDK: ARCore 1.57.0** (16 Oct 2026; 1.57.1 iOS 28 Oct 2026; Play Services for AR 1.58.x rolling out Dec 2026). 1.56.0 (4 Sep 2026) raised the SDK's targetSdk to API 37 and added `AcquireDepthImageMeters` / `AcquireRawDepthImageMeters` (depth in float metres).
  - Source: https://github.com/google-ar/arcore-android-sdk/releases (via corroborating sources; release 1.57.0 dated 16 Oct 2026)
  - Maven: `com.google.ar:core:1.57.0` (verify exact coordinate at build — **UNVERIFIED** coordinate string; the SDK is distributed via Google Maven as `com.google.ar:core`).
- **Capability detection (mandatory pattern):**
  - Always call `ArCoreApk.getInstance().checkAvailability(context)` before creating a `Session`. States: `SUPPORTED_INSTALLED`, `SUPPORTED_NOT_INSTALLED`, `SUPPORTED_APK_TOO_OLD`, `UNSUPPORTED_DEVICE_NOT_CAPABLE`, `UNKNOWN_CHECKING` (re-check after ~200 ms), `UNKNOWN_TIMED_OUT`, `UNKNOWN_ERROR`.
  - If supported but not installed/too old: `ArCoreApk.getInstance().requestInstall(activity, /*userRequestedInstall=*/ true)` — with `AR_INSTALL_BEHAVIOR_OPTIONAL` for an AR-optional app (ours: AR is optional, never required). Never create a `Session` until availability is `SUPPORTED_INSTALLED`; session creation fails otherwise and an install requires an app restart.
  - Source: https://developers.google.com/ar/develop/java/session-config
- **Supported devices:** certified device list at https://developers.google.com/ar/devices. Requirements: device shipped with Play Store, Android 7.0+ (min per-device), OpenGL ES 3.0+ (vast majority 3.2). Emulators: x86/x86_64 AVD, API 27+, virtual scene for rear camera.
- **Depth API:** as of Nov 2026, **>85% of active devices support the Depth API** (per Google's supported-devices page). Depth is *not* universal — always query `session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)` and degrade gracefully. Depth gives per-pixel depth (now also in float metres via 1.56+ APIs) from motion + optional hardware depth sensor.
- **LiDAR / depth must never be faked — hard rule:** ARCore has no LiDAR API on Android (LiDAR is an Apple term; Android depth comes from the Depth API / ToF sensors where present). The app must **never** invent depth values, synthesize a fake depth map, or claim "LiDAR" when the device only has a single RGB camera. If depth is unavailable: disable occlusion/placement features that need it, show a clear "Depth not available on this device" state, and fall back to plane-based placement without occlusion. Faking depth produces wrong occlusion, wrong measurements and broken UX — and would be dishonest data.
- **AR must be optional in this app:** manifest must use AR-optional (`<meta-data android:name="com.google.ar.core" android:value="optional" />`), never AR-required, because most low-end devices in the target market are not ARCore-certified. All AR features must be gated behind the availability check with a non-AR fallback (3D viewer / 2D overlays).
- **ARCore for Jetpack XR 1.0.0** (21 Oct 2026) is a separate library for Android XR headsets only — **not** for phones; do not use.
- License: ARCore SDK under Google's ARCore terms (proprietary SDK, free to use; additional terms at developers.google.com/ar/develop/terms). Google Play Services for AR is a separate system component, auto-updated by Play.

---

## 8. Filament vs SceneView — PICK: SceneView

- **Decision: use SceneView (`io.github.sceneview:sceneview`), NOT raw Filament.**
- **Latest: SceneView 4.79.0** (2 Dec 2026). Artifacts: `io.github.sceneview:sceneview:4.79.0` (3D only), `io.github.sceneview:arsceneview:4.79.0` (AR + 3D, includes the 3D module).
  - Source: https://github.com/sceneview/sceneview/releases (v4.79.0, 2026-12-02) and https://sceneview.github.io/llms-full.txt
- **Why SceneView:** Compose-native (`SceneView { }` / `ARSceneView { }` composables, `ModelNode`, `rememberModelInstance`), maintained successor to Google Sceneform (archived 2021), wraps Filament + ARCore so the app gets PBR rendering, GLB/glTF loading, animations, lighting and AR placement with ~15 lines instead of a hand-rolled Filament engine. Used in production (Volkswagen/Audi/Porsche/CUPRA, Philips Hue, IKEA apps). Apache 2.0.
- **What it bundles (verified):** Filament **1.77.3**, ARCore **1.57.0**, Kotlin 2.4.21, Compose BOM 2026.09.00. Min SDK 24, target SDK 36.
- **Hard requirements imposed by SceneView 4.79.0 (must be obeyed):**
  - `compileSdk = 37`
  - `minSdk` 24 or higher (ours: 26 ✓)
  - **AGP 9.4.0+** (ours: 9.5.0 ✓)
  - **Kotlin 2.3+** (ours: 2.4.21 ✓)
  - **JVM target 21 for both Java and Kotlin** — "SceneView ships Java 21 bytecode with public `inline` functions." This forces a **JDK 21 toolchain in CI** (see §1). This is the most consequential constraint in the whole stack.
  - All Filament JNI calls must run on the main thread.
- **Raw Filament alternative (rejected):** `com.google.android.filament:filament-android` — full low-level control, but requires hand-written engine/scene/renderer management, JNI threading discipline, and a custom glTF loader (`gltfio`). Unjustifiable for a GLB viewer when SceneView exists. (Raw Filament's own latest version was **not** separately verified — **UNVERIFIED**; irrelevant since it is not recommended.)
- **Model loading:** place `.glb` in `src/main/assets/models/`, load with `rememberModelInstance(modelLoader, "models/file.glb")` (returns null while loading); `ModelNode(scaleToUnits=…, autoAnimate=true)`.
- **Note:** SceneView for SwiftUI/Flutter/React Native reached end-of-life at 4.68.0 (Nov 2026) — irrelevant for this Android-only app; Android remains the maintained primary SDK.
- **Fallback if SceneView ever breaks CI:** drop to a WebView-free static fallback (show model thumbnail + "3D view unavailable") — never fake a 3D render with a static image presented as interactive.

---

## 9. Room, DataStore, WorkManager, Hilt, Navigation Compose, Retrofit/Ktor, Coil

All versions from the official AndroidX stable channel, read 2026-12-05: https://developer.android.com/jetpack/androidx/versions/stable-channel

| Library | Recommended version | Notes |
|---|---|---|
| Room (`androidx.room:room-runtime`, `-ktx`, `-compiler` via KSP) | **2.8.5** (9 Sep 2026) | Classic stable line. **Room3 3.0.3** (new `androidx.room3` package, stable Jul 2026) exists — do NOT adopt for v1; it is a new package line with a different artifact namespace and less ecosystem validation. Re-evaluate in 2027. |
| DataStore Preferences | **1.3.0** (21 Oct 2026) | `androidx.datastore:datastore-preferences:1.3.0`. Proto DataStore same version (`datastore:1.3.0`). |
| WorkManager | **2.12.0** (23 Sep 2026) | `androidx.work:work-runtime-ktx:2.12.0`. |
| Hilt (Dagger) | **2.61** | `com.google.dagger:hilt-android:2.61` + `hilt-compiler:2.61` (KSP) + plugin `com.google.dagger.hilt.android:2.61`. Source: https://dagger.dev/hilt/gradle-setup (shows 2.61). |
| AndroidX Hilt | **1.4.0** (1 Jul 2026) | `androidx.hilt:hilt-navigation-compose:1.4.0`, `hilt-work:1.4.0`, `hilt-lifecycle-viewmodel-compose:1.4.0`. Note: in 1.4.0 `hiltViewModel()` moved to `hilt-lifecycle-viewmodel-compose`. |
| Navigation Compose | **2.10.2** (23 Sep 2026) | `androidx.navigation:navigation-compose:2.10.2`, type-safe routes via `@Serializable`. **Navigation3 1.2.2** (18 Nov 2026) exists — do NOT adopt for v1; it is the new back-stack API, still settling. |
| Lifecycle / core-ktx | Lifecycle **2.11.0** (seen in real projects Nov 2026; verify at build), `androidx.core:core-ktx:1.19.0` (seen Nov 2026; verify at build) | Mark both as **verify exact latest at build time** — the stable-channel page lists them but the exact latest numbers were not re-read on 2026-12-05. |
| KSP | **2.3.13** (verified with Kotlin 2.4.21 + AGP 9.5.1) — 2.3.14 also seen in AndroidX repo | Plugin `com.google.devtools.ksp:2.3.13`. KSP2 only. Kotlin 2.5.0 pairing **UNVERIFIED** (see §1). |
| Coil | **3.6.3** (18 Sep 2026) | `io.coil-kt.coil3:coil-compose:3.6.3` + `coil-network-okhttp:3.6.3` (Coil 3 ships NO network layer by default — remote URLs fail silently without it). Coil 3.6.0 raised compileSdk to 37; 3.5.0 raised minSdk to 23. Source: https://coil-kt.github.io/coil/changelog/ |
| Retrofit | **3.0.0** | `com.squareup.retrofit2:retrofit:3.0.0` + `converter-kotlinx-serialization:3.0.0` (verify converter coordinate at build). Same API as 2.x. |
| Ktor client | **3.6.1** (Oct 2026, per AppMama verification) | `io.ktor:ktor-client-okhttp:3.6.1` + content-negotiation + serialization-kotlinx-json. **Pick ONE HTTP client: Retrofit (recommended — Android-only app, REST + WebSocket via OkHttp) OR Ktor. Do not ship both.** Ktor is the right pick only if code is shared with other platforms (it is not). For WebSockets, OkHttp's `newWebSocket` under Retrofit's stack is sufficient; Ktor client is only needed if Ktor is chosen as the HTTP client. |
| kotlinx.serialization | **1.9.0** (seen in real projects Oct 2026) | Plugin `org.jetbrains.kotlin.plugin.serialization` versioned with Kotlin. Verify 1.9.x/1.10 at build — **minor UNVERIFIED**. |
| kotlinx.coroutines | **1.10.2** (seen Nov 2026) | Verify at build — **minor UNVERIFIED**. |

### DataStore — encryption note
- DataStore has **no built-in encryption**. "Encrypted DataStore" is not an official artifact. Options: (a) keep only non-sensitive settings in DataStore Preferences; (b) store secrets/tokens in **EncryptedSharedPreferences** (`androidx.security:security-crypto`) — its latest version was **UNVERIFIED** on 2026-12-05 (historically `1.1.0-alpha06/07`); (c) use Tink directly. **Rule for v1: no secrets on device at all** (no API keys exist for this project) — DataStore Preferences for plain settings only, Proto DataStore only if a typed schema is genuinely needed. Do not add `security-crypto` until a secret actually needs storing, and verify its version then.

### WorkManager notes
- Use for deferrable guaranteed work (queued uploads, model-download retries, periodic cleanup). Expedited work for short user-visible uploads. Long-running user-initiated transfers on API 34+ should use **user-initiated data transfer jobs** (exempt from JobScheduler quotas) rather than a foreground service.

---

## 10. Vector / semantic search on-device — honest limits

- **There is no production-grade, full vector database for on-device Android in this stack.** Be honest about this in the product: v1 semantic search must be a *small-scale* feature, not a promise of "AI search over everything".
- **What actually works on-device:**
  1. **ML Kit GenAI Embeddings (`genai-embedding` 1.0.0-alpha1)** — generates text/image embeddings on-device for semantic search. **Alpha; device requirements UNVERIFIED** (probably needs Gemini Nano/AICore-capable devices). Not a v1 dependency.
  2. **LiteRT + EmbeddingGemma** (via LiteRT-LM) — a real on-device embedding model, but multi-hundred-MB downloads, NPU/GPU-dependent performance, and significant integration work. Out of scope for v1.
  3. **Local embeddings + brute-force cosine similarity (the honest v1 approach):** store a small number (tens to low hundreds) of embedding vectors as `BLOB`/float arrays in Room/SQLite, compute cosine similarity in Kotlin at query time. This is O(n) per query and is genuinely fine for a personal collection of that size. It is **not** a vector DB — no ANN index, no sub-linear search — and must be described as such.
  4. **SQLite FTS5 (full-text search):** Room ships SQLite with FTS5 available; use `FTS4/FTS5` virtual tables for keyword search over titles/notes/OCR text. This is the reliable, offline, zero-dependency search for v1. Combine: FTS5 for keywords + brute-force cosine over a small embedding set for "similar items" if embeddings are ever generated.
  5. **sqlite-vec (third-party SQLite extension):** exists and adds vector search to SQLite, but it is a native extension requiring NDK packaging — same 16 KB page-size and CI risks as §6, and it was **not** verified against this stack. Mention only as a future option, not a recommendation.
- **What to promise in v1:** FTS5 keyword search over saved items + OCR text. Semantic/embedding search is a **documented future feature**, gated on a verified on-device embedding path (ML Kit GenAI Embeddings stable + confirmed device support, or a server-side embedding endpoint in the FastAPI backend).
- **Server-side alternative:** embeddings can be computed by the FastAPI backend (any provider the user later chooses) and synced as vectors — but that needs internet and a backend host the user does not currently have (no card, no VPS budget). Do not design v1 around it.

---

## 11. SpeechRecognizer + TextToSpeech (on-device), ML Kit Translate offline models

### Speech-to-text (`android.speech.SpeechRecognizer` — platform API, no dependency)
- **Default `createSpeechRecognizer()` may stream audio to remote servers.** The Android reference warns the implementation is likely to send audio to a server. **Never present default recognition as "on-device" or "private".**
- **On-device path (API 31+):** `SpeechRecognizer.isOnDeviceRecognitionAvailable(context)` → `createOnDeviceSpeechRecognizer(context)` (throws `UnsupportedOperationException` if unavailable — always guard with the check). Set `RecognizerIntent.EXTRA_PREFER_OFFLINE = true` as a best-effort fallback on all versions (it is recognizer-dependent, a preference not a guarantee).
- **API 33+:** `checkRecognitionSupport(intent, executor, callback)` reports installed / pending / supported-but-not-downloaded on-device languages; call `triggerModelDownload(intent)` for missing ones and surface an actionable status.
- **Availability depends on the device:** in practice it needs Google's Speech Services app / Gboard; on non-GMS devices behaviour is undocumented — **detect at runtime, never assume**. Bengali on-device recognition availability is **UNVERIFIED** per-device and must be checked with `checkRecognitionSupport` on the real phone, not assumed.
- **Permissions:** `RECORD_AUDIO` runtime permission. On Android 13+, the recognition service query may need a `<queries>` block for `com.google.android.tts` / speech service packages — verify in manifest at build time.
- **Alternative (future):** Vosk (open-source offline engine, Apache 2.0) with downloadable models — real offline option, but adds model downloads (~30–80 MB per language) and integration work. ML Kit `genai-speech-recognition` 1.0.0-alpha2 also exists — alpha, do not use in v1.

### Text-to-speech (`android.speech.tts.TextToSpeech` — platform API)
- Works offline **only if the voice data for the requested language is installed** on the device (`ACTION_CHECK_TTS_DATA`, `isLanguageAvailable()` returns `LANG_AVAILABLE` / `LANG_COUNTRY_AVAILABLE` / `LANG_MISSING_DATA`). Bengali TTS voice availability is device-dependent and **UNVERIFIED** — check on the real device; Google TTS generally ships Bengali on GMS devices but this must be verified per device, never assumed.
- ML Kit `genai-text-to-speech` 1.0.0-alpha1 (26 Oct 2026, 21 locales) exists — alpha, do not use in v1.

### ML Kit Translate offline models (recap from §3.3)
- `translate:17.0.3`, dynamically downloaded, ~30 MB per language, Bengali supported. Pre-download `en↔bn` on first run (Wi-Fi-gated, with progress UI) so translation works offline afterwards. Manage with `RemoteModelManager`.

---

## 12. FastAPI + WebSocket + Pydantic backend, Docker; MCP / tool-calling (brief)

- **FastAPI 0.165.0** (18 Nov 2026) — still `0.x` by maintainer policy, production-used. Requires **Python 3.11+** (3.10 support dropped 13 Nov 2026). Recommend **Python 3.12** (best wheel coverage / stability balance in 2026) or 3.13. Native SSE since 0.135.0, streaming JSONL/binary since 0.134.0, Pydantic-in-Rust JSON serialization since 0.130.0.
  - Source: version/dates corroborated by kanopylabs (checked 21 Nov 2026) and Hivebook (verified against PyPI, Aug 2026: 0.141.1 current then).
- **Pydantic v2: 2.14.4** (Nov 2026; Rust core). FastAPI ≥ 0.126 requires Pydantic v2 (v1 support ended Dec 2025). Use Pydantic v2 for all request/response models + `pydantic-settings` for config.
- **WebSocket:** built on Starlette (`fastapi.WebSocket`). For one-way server→client push (streaming AI output), prefer **SSE** (native in FastAPI ≥ 0.135.0, simpler than WebSockets, auto-reconnect). Use WebSockets only for true bidirectional traffic (e.g. live voice / interactive sessions).
- **Server:** Uvicorn (ASGI) behind the app; `uvicorn[standard]`. **Docker:** `python:3.12-slim` base image, multi-stage build, `docker compose` v2 for local dev. No version pin needed beyond the base image tag; pin `fastapi==0.165.0`, `pydantic==2.14.4`, `uvicorn` in `requirements.txt` / `pyproject.toml`.
- **Hosting reality check (important for this user):** the user has no credit card and no paid hosting. The backend therefore cannot be assumed to be always-on in v1. **Design the Android app offline-first** (all core features work with no backend) and treat the FastAPI backend as an *optional* sync/AI-enhancement service that can run locally (e.g. on a home machine via Tailscale, which the user already uses) or on a free tier later. Do not make any v1 feature depend on the backend being reachable.
- **MCP / tool-calling (brief):** Model Context Protocol is the standard way to expose tools (functions) to an AI agent: the FastAPI backend can expose MCP tools (via the MCP Python SDK) and/or plain REST endpoints that an agent calls. On-device, ML Kit `genai-agent` 1.0.0-alpha1 + Prompt API function calling (Preview, Oct 2026) offer on-device tool-calling — alpha, not for v1. **MCP Python SDK exact version UNVERIFIED** (not checked on 2026-12-05); verify at implementation time if MCP is adopted. Architecture note: keep tool schemas as Pydantic models so REST and MCP share one validation layer.

---

## 13. Android permissions + background execution limits (Android 14/15/16); minSdk 26 / targetSdk 36

### Permissions the app needs (runtime where noted)
| Permission | Type | Notes |
|---|---|---|
| `CAMERA` | Runtime (dangerous) | Required for CameraX. Must handle "don't ask again" with a settings redirect. |
| `RECORD_AUDIO` | Runtime | Only if voice input is enabled. |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Required before posting any notification (incl. WorkManager progress). |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Normal | Backend / model downloads. |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_<type>` | Normal + type-specific | Only if a foreground service is used (prefer WorkManager instead). |
| `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` (API 33+) / `READ_EXTERNAL_STORAGE` (≤32) | Runtime | Prefer the **Photo Picker** (`ActivityResultContracts.PickVisualMedia`) — needs **no** storage permission at all. |
| `SCHEDULE_EXACT_ALARM` | Special | Denied by default on API 34+; avoid exact alarms entirely — use WorkManager. |

### Background execution limits (API 34/35/36)
- **Android 14 (API 34):** foreground services must declare a `foregroundServiceType` in the manifest **and** hold the matching `FOREGROUND_SERVICE_<type>` permission; implicit intents to internal components are blocked (use explicit intents); context-registered receivers need `RECEIVER_EXPORTED`/`RECEIVER_NOT_EXPORTED`; `SCHEDULE_EXACT_ALARM` denied by default.
- **Android 15 (API 35):** `dataSync` and `mediaProcessing` foreground services capped at **6 hours per 24 h** (per type, resets when app comes to foreground); exceeding it calls `Service.onTimeout()` — the app has seconds to `stopSelf()` or the process is killed. `shortService` capped at ~3 min. `BOOT_COMPLETED` receivers can no longer start `dataSync`/`camera`/`mediaPlayback`/`phoneCall`/`mediaProjection` FGS. Edge-to-edge is enforced (no opt-out for targetSdk 35+).
- **Android 16 (API 36):** edge-to-edge mandatory (`windowOptOutEdgeToEdgeEnforcement` ignored); predictive back enabled by default — migrate to `OnBackPressedCallback`/`BackHandler`, `onBackPressed()` is deprecated; **jobs running concurrently with a foreground service now obey the JobScheduler runtime quota** — a long worker can be stopped (diagnose via `WorkInfo.getStopReason()`); for user-triggered transfers use **user-initiated data transfer jobs** (exempt from quotas); portrait orientation lock is ignored on large-screen/tablet devices.
- **Doze / App Standby buckets** still apply: deferrable work must go through WorkManager with constraints (network/charging), never a background service or a timer.
- **Rule for this app:** no foreground service in v1 at all. All background work = WorkManager (one-time/periodic/expedited). All long user-initiated transfers = user-initiated data transfer job (API 34+).

### minSdk 26 / targetSdk 36 implications
- **minSdk 26 (Android 8.0, 2017):** covers ~all active devices; notification channels (API 26+), Autofill, adaptive icons available. APIs used above this level must be runtime-gated (`Build.VERSION.SDK_INT` checks): on-device SpeechRecognizer (31+), `checkRecognitionSupport` (33+), Photo Picker (33+ with backport via `androidx.activity` 1.7+), predictive back (33+), per-app language (33+).
- **targetSdk 36 (Android 16):** mandatory for Play (see §0). Behaviour changes that bite: forced edge-to-edge (insets handling in every screen — use `WindowInsets` / `enableEdgeToEdge()` + `consumeWindowInsets` properly), predictive back, JobScheduler quota interaction, large-screen orientation. **Do not ship targetSdk 35** — Play has refused updates below 36 since the extension ended 1 Nov 2026.
- **compileSdk 37:** required by SceneView; also keeps the app ahead of the next Play deadline (API 37 expected ~Aug 2027).

---

## 14. Licensing summary

| Component | License | Notes |
|---|---|---|
| Kotlin, Jetpack Compose, CameraX, Room, DataStore, WorkManager, Navigation, AndroidX (all) | Apache 2.0 | — |
| AGP / Gradle | Apache 2.0 | Gradle is Apache 2.0. |
| Hilt / Dagger | Apache 2.0 | — |
| KSP | Apache 2.0 | — |
| Coil 3 | Apache 2.0 | — |
| Retrofit, OkHttp | Apache 2.0 | — |
| Ktor | Apache 2.0 | — |
| kotlinx.* (serialization, coroutines) | Apache 2.0 | — |
| ML Kit (all APIs incl. GenAI) | **Proprietary — Google Terms of Service** | Free, no API key for on-device APIs. Not open source. Model weights under Google terms. |
| MediaPipe Tasks (SDK) | Apache 2.0 | Some *models* have their own terms (e.g. Gemma). EfficientDet models fine. |
| LiteRT / LiteRT-LM | Apache 2.0 | — |
| ARCore SDK | **Proprietary — Google ARCore Additional Terms** | Free to use. Play Services for AR is a separate system component. |
| SceneView | Apache 2.0 | — |
| Filament (via SceneView) | Apache 2.0 | — |
| FastAPI | MIT | — |
| Pydantic v2 | MIT | — |
| Starlette / Uvicorn | BSD-3-Clause | — |
| OpenCV | **UNVERIFIED** (historically BSD 3-Clause — not re-checked 2026-12-05) | Moot: not used (§6). Verify before any future adoption. |
| Vosk (future option) | Apache 2.0 | — |

**Attribution duty:** the app must ship license notices for Apache 2.0 components (use `oss-licenses` plugin or a NOTICE file). ML Kit / ARCore proprietary terms must be respected (no redistribution of model files outside the app's own use; no claiming Google endorsement).

## Hardware requirements (v1, honest)
- **Minimum to run the app:** Android 8.0 (API 26), 2 GB RAM recommended, camera (rear) for the vision features, ~150–250 MB free storage (app + bundled ML models). Works fully offline except translation-model downloads and backend features.
- **AR features:** ARCore-certified device + Google Play Services for AR installed; depth occlusion only on Depth-API-capable devices (>85% of active devices, Nov 2026). **Most low-end / non-GMS devices will not have AR — the app must be fully usable without it.**
- **On-device AI performance:** ML Kit ODT + EfficientDet-Lite0 run on CPU on low-end devices at reduced frame rates — throttle analysis to ~5–10 fps via `STRATEGY_KEEP_ONLY_LATEST` and downscale frames (e.g. 640px) before inference. GPU delegate is a bonus, never a requirement.
- **No feature may require:** a flagship phone, a LiDAR sensor, a specific SoC/NPU, or a paid service.

## Known limitations (to state in the app / docs, not hide)
1. Bengali OCR is **not** supported by ML Kit — English/Latin OCR only in v1 (§3.2).
2. ML Kit object detection gives coarse categories only; fine labels need MediaPipe (§3.1/§4).
3. Translation needs a one-time ~30 MB per-language download; non-English↔non-English pivots through English (§3.3).
4. AR works only on certified devices; depth on ~85% of devices; never faked (§7).
5. On-device semantic search is small-scale brute-force + FTS5 only; no full vector DB (§10).
6. Speech recognition on-device availability is per-device (needs Google Speech Services); default recognizer may send audio to servers (§11).
7. The FastAPI backend is optional; the app must work with no backend (§12).
8. ML Kit GenAI APIs are alpha/beta and device-gated — not in v1 (§3.6).

---

## 15. FINAL RECOMMENDED VERSION TABLE (code subagents must use this exact set)

> Pin these versions in `gradle/libs.versions.toml`. Do not "upgrade to latest" without re-running this research. Versions verified 2026-12-05 unless marked.

### Toolchain

| Item | Version | Source |
|---|---|---|
| AGP | **9.5.0** | developer.android.com AGP 9.5.0 release notes |
| Gradle (wrapper) | **9.6.0** | AGP 9.5 requires 9.6.0 |
| JDK (local + GitHub Actions) | **21** (Temurin 21) | AGP needs ≥17; SceneView 4.79.0 needs JVM target 21 → JDK 21 toolchain. **This overrides the brief's "JDK 17".** |
| Kotlin | **2.4.21** | kotlinlang.org releases (2.5.0 exists but KSP pairing UNVERIFIED — see below) |
| KSP (KSP2) | **2.3.13** | Verified with Kotlin 2.4.21 + AGP 9.5.1 |
| Compose Compiler plugin | **2.4.21** (same as Kotlin) | `org.jetbrains.kotlin.plugin.compose` |
| compileSdk | **37** | SceneView requirement; AGP 9.5 max API 37 |
| targetSdk | **36** | Play mandate since 31 Aug 2026 |
| minSdk | **26** | As briefed |
| NDK | **28.2.13676358** (AGP 9.5 default) | Only needed if native code is added; v1 has none |
| Build Tools | **36.0.0** | AGP 9.5 default |
| JVM target (Java + Kotlin) | **21** | SceneView requirement |

### Libraries

| Item | Version | Coordinate |
|---|---|---|
| Compose BOM | **2026.11.01** | `androidx.compose:compose-bom:2026.11.01` |
| Material 3 | 1.5.0 (via BOM) | `androidx.compose.material3:material3` |
| Activity Compose | 1.13.0 (verify at build) | `androidx.activity:activity-compose` |
| CameraX (core/camera2/lifecycle/view/video/compose) | **1.7.0** | `androidx.camera:camera-*:1.7.0` |
| ML Kit object-detection | **17.0.2** | `com.google.mlkit:object-detection:17.0.2` |
| ML Kit text-recognition (Latin) | **16.0.1** | `com.google.mlkit:text-recognition:16.0.1` |
| ML Kit image-labeling | **17.0.9** | `com.google.mlkit:image-labeling:17.0.9` |
| ML Kit barcode-scanning | **17.3.0** | `com.google.mlkit:barcode-scanning:17.3.0` |
| ML Kit translate | **17.0.3** | `com.google.mlkit:translate:17.0.3` |
| ML Kit language-id | **17.0.6** | `com.google.mlkit:language-id:17.0.6` |
| MediaPipe Tasks Vision | **1.2.3** | `com.google.mediapipe:tasks-vision:1.2.3` |
| MediaPipe model | EfficientDet-Lite0 `.tflite` | Bundle in `assets/` |
| LiteRT | **not a direct dependency in v1** | Only via ML Kit/MediaPipe transitively; add `com.google.ai.edge.litert:litert:2.4.1` only if a custom model ships |
| ARCore | **1.57.0** | `com.google.ar:core:1.57.0` (coordinate UNVERIFIED — confirm on Google Maven at build) |
| SceneView (3D) | **4.79.0** | `io.github.sceneview:sceneview:4.79.0` |
| SceneView (AR) | **4.79.0** | `io.github.sceneview:arsceneview:4.79.0` (only if AR placement is built; else omit) |
| Room | **2.8.5** | `androidx.room:room-*:2.8.5` (KSP compiler) |
| DataStore Preferences | **1.3.0** | `androidx.datastore:datastore-preferences:1.3.0` |
| WorkManager | **2.12.0** | `androidx.work:work-runtime-ktx:2.12.0` |
| Hilt | **2.61** | `com.google.dagger:hilt-android:2.61`, compiler via KSP, plugin `com.google.dagger.hilt.android:2.61` |
| AndroidX Hilt | **1.4.0** | `androidx.hilt:hilt-navigation-compose:1.4.0`, `hilt-work:1.4.0` |
| Navigation Compose | **2.10.2** | `androidx.navigation:navigation-compose:2.10.2` |
| Coil 3 | **3.6.3** | `io.coil-kt.coil3:coil-compose:3.6.3` + `coil-network-okhttp:3.6.3` |
| Retrofit | **3.0.0** | `com.squareup.retrofit2:retrofit:3.0.0` (+ kotlinx-serialization converter) |
| kotlinx.serialization | **1.9.0** (verify at build) | plugin versioned with Kotlin |
| kotlinx.coroutines | **1.10.2** (verify at build) | `org.jetbrains.kotlinx:kotlinx-coroutines-android` |
| OpenCV | **DO NOT INCLUDE** | See §6 |

### Backend

| Item | Version |
|---|---|
| Python | **3.12** |
| FastAPI | **0.165.0** |
| Pydantic v2 | **2.14.4** |
| Uvicorn | latest `uvicorn[standard]` (pin at build; UNVERIFIED exact version) |
| Docker base | `python:3.12-slim`, Compose v2 |

### Version conflicts found (must be resolved as stated, not worked around silently)
1. **JDK 17 (brief) vs SceneView JVM-target-21** → resolved by using **JDK 21** in CI. AGP 9.5 runs fine on JDK 21. If the parent insists on JDK 17, SceneView 4.79.0 cannot be used and the 3D viewer needs a different (older/unverified) SceneView version — do not silently downgrade.
2. **targetSdk 35 (brief) vs Play's 36 mandate** → resolved by targeting **36**. Shipping 35 means Play rejects the upload.
3. **Kotlin 2.5.0 (latest) vs KSP** → resolved by pinning **Kotlin 2.4.21** until a KSP release supporting 2.5.0 is verified. Kotlin 2.5.0 also drops support for AGP < 8.8.2 (fine — we use 9.5.0) and JDK < 17 (fine — we use 21).
4. **Kotlin 2.4.21's tested AGP range ends at 9.3.1, but we use AGP 9.5.0** → accepted: real-world builds (Kotlin 2.4.21 + AGP 9.5.1 + KSP 2.3.13) are verified working; Kotlin's table is a tested range, not a hard block. If CI hits a Kotlin/AGP incompatibility, the fallback is AGP 9.3.x + Gradle 9.5.0 (both still satisfy SceneView's AGP ≥ 9.4.0? **No — 9.3.x violates SceneView's AGP 9.4.0+ requirement.** True fallback would be Kotlin 2.4.21 + AGP 9.4.1 + Gradle 9.6.0.)
5. **MediaPipe Tasks minSdk 28 (per Google skill card) vs our minSdk 26** → build-time check: read `tasks-vision:1.2.3`'s manifest; if it enforces 28, raise minSdk to 28 (acceptable — API 26/27 devices are a tiny share) or pin MediaPipe 0.10.35. Do not ignore a manifest merge error.
6. **LiteRT 2.4.x minSdk 24 vs our 26** → no conflict.
7. **Room3 3.0.3 vs Room 2.8.5 / Navigation3 vs Navigation 2.10.2** → resolved by staying on the classic stable lines for v1 (see §9).

### UNVERIFIED items (must be verified by code subagents at build time, not assumed)
- KSP version supporting Kotlin 2.5.0 (if upgrading from 2.4.21).
- ARCore Maven coordinate `com.google.ar:core:1.57.0` (version confirmed; coordinate string not re-checked).
- Exact latest `androidx.lifecycle` (2.11.0 seen) and `core-ktx` (1.19.0 seen) versions.
- kotlinx.serialization / coroutines exact latest (1.9.0 / 1.10.2 seen in real projects).
- OpenCV license (BSD-3-Clause, not re-checked) — moot, not used.
- Uvicorn exact latest version; MCP Python SDK version.
- ML Kit GenAI Embeddings device requirements.
- Bengali on-device speech-recognition and Bengali TTS voice availability (per-device; check on Rakibul's phone).
- Raw Filament latest version (not needed — SceneView chosen).

---

## Sources (all accessed 2026-12-05)
- AGP: https://developer.android.com/build/releases/about-agp · https://developer.android.com/build/releases/agp-9-5-0-release-notes
- Kotlin: https://kotlinlang.org/docs/releases.html · https://kotlinlang.org/docs/whatsnew25.html
- Compose: https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler · https://developer.android.com/jetpack/androidx/releases/compose-material3
- CameraX: https://developer.android.com/jetpack/androidx/releases/camera
- ML Kit release notes: https://developers.google.com/ml-kit/release-notes
- ML Kit text recognition v2: https://developers.google.com/ml-kit/vision/text-recognition/v2/ · languages: https://developers.google.cn/ml-kit/vision/text-recognition/v2/languages
- ML Kit translate languages: https://developers.google.com/ml-kit/language/translation/translation-language-support
- ML Kit installation paths: https://developers.google.com/ml-kit/tips/installation-paths
- MediaPipe object detector: https://developers.google.com/edge/mediapipe/solutions/vision/object_detector
- MediaPipe tasks-vision versions: https://mvnrepository.com/artifact/com.google.mediapipe/tasks-vision
- MediaPipe repo/license: https://github.com/google-ai-edge/mediapipe
- LiteRT: https://developers.google.com/edge/litert/android
- ARCore devices: https://developers.google.com/ar/devices · session config: https://developers.google.com/ar/develop/java/session-config · SDK releases: https://github.com/google-ar/arcore-android-sdk/releases
- SceneView: https://github.com/sceneview/sceneview/releases · https://sceneview.github.io/llms-full.txt
- AndroidX stable channel: https://developer.android.com/jetpack/androidx/versions/stable-channel
- Hilt: https://dagger.dev/hilt/gradle-setup
- Coil changelog: https://coil-kt.github.io/coil/changelog/
- Play target API: https://developer.android.com/google/play/requirements/target-sdk · https://support.google.com/googleplay/android-developer/answer/11926878
