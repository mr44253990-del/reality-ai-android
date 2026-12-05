package com.rakibul.realityai.domain.translation

import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await

/**
 * On-device translation via ML Kit. Translation models are downloaded on
 * demand (one per language) and then work fully offline. Language
 * identification is bundled and needs no download.
 *
 * Model download progress: ML Kit's download Task does not expose a
 * reliable percentage, so the UI reports an indeterminate "Downloading…"
 * state rather than a fake percentage.
 */
@Singleton
class TranslatorService @Inject constructor() {

    // ML Kit clients are created LAZILY, not in the constructor: both
    // LanguageIdentification.getClient() and RemoteModelManager.getInstance()
    // need an initialised MlKitContext (i.e. a running Android app) and
    // throw IllegalStateException in plain JVM unit tests (CI run
    // 47489034132: all 4 TranslatorLanguageTest cases failed at
    // TranslatorService.<init>). The pure helpers below (supportedLanguages,
    // displayNameFor, toTranslateLanguage) must stay usable without a
    // client, so construction never touches ML Kit.
    private val languageIdentifierLazy = lazy { LanguageIdentification.getClient() }
    private val languageIdentifier: com.google.mlkit.nl.languageid.LanguageIdentifier
        get() = languageIdentifierLazy.value
    private val remoteModelManagerLazy = lazy { RemoteModelManager.getInstance() }
    private val remoteModelManager get() = remoteModelManagerLazy.value
    private val translators = mutableMapOf<Pair<String, String>, Translator>()

    /** BCP 47 tag of the most likely language, or "und" when undetermined. */
    suspend fun identifyLanguage(text: String): String = runCatching {
        languageIdentifier.identifyLanguage(text).await()
    }.getOrDefault("und")

    /** All languages ML Kit can translate, sorted by English display name. */
    fun supportedLanguages(): List<LanguageOption> =
        TranslateLanguage.getAllLanguages()
            .map { LanguageOption(code = it, displayName = displayNameFor(it)) }
            .sortedBy { it.displayName }

    /** Display name in English ("English", "Bengali", …) — deterministic for tests. */
    fun displayNameFor(languageTag: String): String {
        if (languageTag == "und") return "Unknown"
        val name = Locale.forLanguageTag(languageTag).getDisplayLanguage(Locale.ENGLISH)
        return name.ifBlank { languageTag }
    }

    /** ML Kit translate code for a BCP 47 tag, or null when unsupported. */
    fun toTranslateLanguage(languageTag: String): String? =
        TranslateLanguage.fromLanguageTag(languageTag)

    /** Whether the translation model for [languageTag] is already on-device. */
    suspend fun isModelDownloaded(languageTag: String): Boolean = runCatching {
        val model = TranslateRemoteModel.Builder(languageTag).build()
        remoteModelManager.isModelDownloaded(model).await()
    }.getOrDefault(false)

    /**
     * Download the models for [sourceTag] → [targetTag] if needed.
     * Returns [ModelDownloadState.Ready] when both models are on-device.
     * Uses default download conditions (any network); the caller should
     * warn the user the first download needs internet.
     */
    suspend fun ensureModels(sourceTag: String, targetTag: String): ModelDownloadState {
        val translator = translatorFor(sourceTag, targetTag)
        return runCatching {
            if (isModelDownloaded(sourceTag) && isModelDownloaded(targetTag)) {
                return ModelDownloadState.Ready
            }
            val conditions = DownloadConditions.Builder().build()
            translator.downloadModelIfNeeded(conditions).await()
            ModelDownloadState.Ready
        }.getOrElse { ModelDownloadState.Failed(it.message ?: "Model download failed") }
    }

    /** Translate [text]. Call [ensureModels] first when models may be missing. */
    suspend fun translate(text: String, sourceTag: String, targetTag: String): Result<String> =
        runCatching {
            translatorFor(sourceTag, targetTag).translate(text).await()
        }

    private fun translatorFor(sourceTag: String, targetTag: String): Translator =
        translators.getOrPut(sourceTag to targetTag) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(sourceTag)
                .setTargetLanguage(targetTag)
                .build()
            Translation.getClient(options)
        }

    fun close() {
        translators.values.forEach { runCatching { it.close() } }
        translators.clear()
        // Only close the identifier if it was ever created.
        if (languageIdentifierLazy.isInitialized()) {
            runCatching { languageIdentifier.close() }
        }
    }
}

data class LanguageOption(val code: String, val displayName: String)

sealed interface ModelDownloadState {
    data object NotDownloaded : ModelDownloadState
    data object Downloading : ModelDownloadState
    data object Ready : ModelDownloadState
    data class Failed(val message: String) : ModelDownloadState
}
