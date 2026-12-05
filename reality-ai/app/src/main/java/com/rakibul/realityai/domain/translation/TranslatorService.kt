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

    /**
     * Display name in English ("English", "Bengali", …) — deterministic.
     * A curated map is used first on purpose: java.util.Locale's English
     * names differ between runtimes (the CI JDK calls "bn" "Bangla" while
     * Android calls it "Bengali" — CI run 47489586672 failed on exactly
     * that), so the language picker would show different names on different
     * devices. Anything not in the map falls back to Locale.
     */
    fun displayNameFor(languageTag: String): String {
        if (languageTag == "und") return "Unknown"
        ENGLISH_NAMES[languageTag]?.let { return it }
        val name = Locale.forLanguageTag(languageTag).getDisplayLanguage(Locale.ENGLISH)
        return name.ifBlank { languageTag }
    }

    companion object {
        private val ENGLISH_NAMES = mapOf(
            "en" to "English", "bn" to "Bengali", "es" to "Spanish",
            "hi" to "Hindi", "ar" to "Arabic", "fr" to "French",
            "de" to "German", "pt" to "Portuguese", "ru" to "Russian",
            "ja" to "Japanese", "zh" to "Chinese", "ko" to "Korean",
            "it" to "Italian", "ur" to "Urdu", "tr" to "Turkish",
            "nl" to "Dutch", "sv" to "Swedish", "pl" to "Polish",
            "uk" to "Ukrainian", "vi" to "Vietnamese", "th" to "Thai",
            "id" to "Indonesian", "ms" to "Malay", "ta" to "Tamil",
            "te" to "Telugu", "mr" to "Marathi", "pa" to "Punjabi",
            "gu" to "Gujarati", "kn" to "Kannada", "ml" to "Malayalam",
            "fa" to "Persian", "ne" to "Nepali", "si" to "Sinhala",
            "my" to "Burmese", "km" to "Khmer", "am" to "Amharic",
            "sw" to "Swahili", "af" to "Afrikaans", "sq" to "Albanian",
            "hy" to "Armenian", "eu" to "Basque", "be" to "Belarusian",
            "bs" to "Bosnian", "bg" to "Bulgarian", "ca" to "Catalan",
            "hr" to "Croatian", "cs" to "Czech", "da" to "Danish",
            "et" to "Estonian", "fi" to "Finnish", "ka" to "Georgian",
            "el" to "Greek", "hu" to "Hungarian", "is" to "Icelandic",
            "ga" to "Irish", "he" to "Hebrew", "iw" to "Hebrew",
            "la" to "Latin", "lv" to "Latvian", "lt" to "Lithuanian",
            "mk" to "Macedonian", "mt" to "Maltese", "no" to "Norwegian",
            "nb" to "Norwegian Bokmål", "ro" to "Romanian", "sr" to "Serbian",
            "sk" to "Slovak", "sl" to "Slovenian", "so" to "Somali",
            "su" to "Sundanese", "cy" to "Welsh", "yi" to "Yiddish",
            "yo" to "Yoruba", "zu" to "Zulu",
        )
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
