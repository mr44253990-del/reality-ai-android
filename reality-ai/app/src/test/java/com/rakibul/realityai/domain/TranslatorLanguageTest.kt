package com.rakibul.realityai.domain

import com.google.mlkit.nl.translate.TranslateLanguage
import com.rakibul.realityai.domain.translation.TranslatorService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Language handling for the translator. [TranslatorService.displayNameFor]
 * is pure java.util.Locale; [TranslateLanguage] lookups are static map
 * lookups in the ML Kit library (no Android runtime needed). The tests
 * below only exercise those two — no model downloads, no network.
 */
class TranslatorLanguageTest {

    // TranslatorService has an @Inject no-arg constructor; instantiate directly.
    private val service = TranslatorService()

    @Test
    fun `display names are English and deterministic`() {
        assertEquals("English", service.displayNameFor("en"))
        assertEquals("Bengali", service.displayNameFor("bn"))
        assertEquals("Spanish", service.displayNameFor("es"))
        assertEquals("Unknown", service.displayNameFor("und"))
    }

    @Test
    fun `supported tags map to translate languages`() {
        assertEquals(TranslateLanguage.ENGLISH, service.toTranslateLanguage("en"))
        assertEquals(TranslateLanguage.BENGALI, service.toTranslateLanguage("bn"))
    }

    @Test
    fun `unsupported tag maps to null`() {
        assertNull(service.toTranslateLanguage("xx"))
        assertNull(service.toTranslateLanguage("und"))
    }

    @Test
    fun `supported language list includes English and Bengali`() {
        val codes = service.supportedLanguages().map { it.code }
        assertTrue(codes.contains("en"))
        assertTrue(codes.contains("bn"))
        // Display names are resolved, never blank.
        assertTrue(service.supportedLanguages().all { it.displayName.isNotBlank() })
    }
}
