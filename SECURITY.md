# SECURITY.md — REALITY AI

## 1. Permissions (AndroidManifest.xml)

Declared in `reality-ai/app/src/main/AndroidManifest.xml`:

| Permission | Why it is declared | Notes |
|---|---|---|
| `CAMERA` | Reality Scanner, document scanning, camera OCR, AR | Runtime permission; the Scanner shows a permission-denied screen with a Settings shortcut |
| `RECORD_AUDIO` | Speech recognition (Translator voice input, Assistant voice input) | Runtime permission; voice features report "not available on this device" when `SpeechRecognizer` is unavailable |
| `INTERNET` | Cloud AI provider calls, model-URL loading in the 3D viewer, ML Kit model downloads | Only used when a provider is configured (or a URL model is opened) |
| `ACCESS_NETWORK_STATE` | Connectivity awareness | — |
| `POST_NOTIFICATIONS` | Reminder notifications (WorkManager `ReminderWorker`) | Runtime permission on Android 13+ |
| `READ_MEDIA_IMAGES` | Gallery pick for Image Intelligence | Scoped media read; no broad storage access |

**Not requested:** no location permission (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` do not appear in the manifest) — that is why memory lat/lng are always null. No contacts, SMS, call, microphone-background, or body-sensor permissions. No `FOREGROUND_SERVICE` declarations were found in the manifest.

AR is optional: `<uses-feature android:name="android.hardware.camera.ar" android:required="false" />` and camera `android:required="false"`. The app must install and run on devices without ARCore. (Note: the manifest does not include the `com.google.ar.core` `optional` meta-data tag that the research recommends — worth adding when the AR screen is next touched; the runtime `ArCoreApk` availability check is what actually gates AR in code.)

## 2. Encrypted key storage (Android)

- The provider API key is stored in Preferences DataStore (`reality_ai_settings`, key `api_key_encrypted`) **only after AES-256/GCM encryption** by `data/local/CryptoHelper.kt`, using a key generated in the **Android KeyStore** (alias `reality_ai_settings_key`). Key material never leaves the KeyStore; the stored value is Base64(IV ‖ ciphertext).
- The key is decrypted only when read back for use (`SettingsStore.getApiKey()`), is never logged, and is never put in a request body — it travels only as an HTTP `Bearer` header (unit-tested in `OpenAiCompatibleProviderTest`).
- The Settings UI shows only whether a key is saved (`hasApiKey`), never the key. Keys can be removed from Settings (`clearApiKey()`).
- **No keys in the repo:** no key is hard-coded anywhere in the app; `gradle.properties` carries an explicit comment to that effect; `.gitignore` excludes `local.properties`, `*.keystore`, `*.jks`.
- Caveat: `security-crypto` 1.1.0-alpha06 is used (via `EncryptedSharedPreferences` availability in the dependency set) — the actual encryption in `CryptoHelper` is hand-rolled AES/GCM + KeyStore, and the alpha library's API surface is one of the CI compile-risk items. The KeyStore approach itself is the standard Android pattern.

## 3. Local-first data

- All memories, knowledge-graph nodes/edges, anchors, and chat history live in on-device Room (`reality_ai.db`) and internal storage (`filesDir/memories/` for image copies). There is **no cloud sync and no analytics SDK** in the project.
- The app works fully on-device without the backend. On-device ML Kit features (detection, labelling, Latin OCR, translation after model download) send **no image or text off the device** — ML Kit on-device APIs need no API key and no network (except the one-time model download).
- Cloud calls happen only when the user configures a provider and turns off "Offline only": chat text (+ tool definitions) goes to the configured provider endpoint. Scanner images are **not** uploaded to the provider by any code found in this survey — the assistant receives scanner *context* (labels/text) via `ScannerContextStore`, not photos. (If a future feature sends images to a provider, that must be disclosed in the UI first.)
- The FastAPI backend receives whatever the caller sends it; its key comes from its own environment and is never accepted from the Android app.

## 4. No secret recording / upload

- The app does not record audio or video in the background, has no background camera use, and declares no foreground services.
- Photos are saved only when the user taps to save a scan/document, into app-internal storage (not the shared gallery). The Database screen shows photo storage used and offers clear-all with confirmation.
- Memory exports (JSON/text) are written only when the user explicitly shares/exports; the text export says "Last seen …", never current location.

## 5. Data deletion

- **Memories:** delete per item (with confirmation) from the Memory detail screen; clear-all from the Database screen (with confirmation).
- **Chat history:** `ChatMessageDao.deleteAll()` exists; whether the Assistant UI exposes a clear-history button is **UNVERIFIED** from the files surveyed — check before claiming it.
- **Anchors / knowledge nodes:** delete per item; deleting a knowledge node also deletes its edges (`KnowledgeGraphRepository`).
- **API key:** removable from Settings; removing it immediately unconfigures the provider (`AiProviderFactory` returns null).
- **Backend:** the reconstruction job store is in-memory only and disappears on restart; there is no user-data persistence on the backend beyond the process lifetime. There is no backend delete endpoint — jobs are not user data, but note this if jobs ever carry uploads.
- **App uninstall** removes the Room database, DataStore (including the encrypted key), and internal-storage images. Note: `android:allowBackup="true"` is set in the manifest, so Android Auto Backup may restore app data (including the encrypted key blob, which is useless without the KeyStore key) to a new device — the KeyStore key itself is not backed up, so a restored key blob cannot be decrypted elsewhere.

## 6. Network rules

- **Outbound, app:** only (a) the configured AI provider base URL (default OpenAI / Gemini OpenAI-compatible endpoint / user-set Ollama URL), (b) ML Kit model downloads from Google, (c) a user-pasted `.glb`/`.gltf` model URL in the 3D viewer. No other hosts are contacted by code found in this survey.
- **Outbound, backend:** only the configured provider's `/chat/completions` endpoint (httpx, 60 s non-streaming / 120 s streaming timeout).
- **Inbound, backend:** FastAPI on port 8000. **CORS is wide open** (`allow_origins=["*"]`, all methods/headers, credentials allowed — `backend/app/main.py`). That is acceptable for a local dev server, but must be narrowed to the app's origin(s) before the backend is exposed on a public host. The backend has no authentication of its own: anyone who can reach it can use the configured provider key. **Do not expose the backend publicly without adding auth and narrowing CORS.**
- **No certificate pinning** is configured in the app's OkHttp client — UNVERIFIED as a requirement; standard TLS is used. Provider keys in transit rely on HTTPS; an `http://` base URL (e.g. a local Ollama over LAN) sends traffic unencrypted on that network — the Ollama default for a physical phone is a LAN address, so users should treat that network as trusted.
- **Secrets in transit/storage, backend:** `OPENAI_API_KEY` from environment only; `.env` is git-ignored; `.env.example` contains only a placeholder. Never log the key (the backend logs no key).

## 7. Honesty / anti-deception rules enforced in code (security-relevant)

- No fake depth/LiDAR: depth is reported only from a real ARCore session; otherwise "not supported" / "unknown".
- No fake AI answers: without a provider, chat/agents/diagnostics-hypothesis report unavailability (HTTP 503 on the backend) instead of inventing text.
- No fake mesh: reconstruction `start` returns 501.
- No fake location: memories carry no location; exports say "Last seen".
- No fake semantic search: search is labelled keyword matching.
- Automation runs only the four approved local tools, and reminders need explicit confirmation.
