package com.rakibul.realityai.domain

import com.rakibul.realityai.data.vision.DetectedLabel
import com.rakibul.realityai.data.vision.VisionAnalysisResult
import com.rakibul.realityai.domain.diagnostics.DiagnosticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsEngineTest {

    private fun resultWith(
        labels: List<String> = emptyList(),
        ocrText: String = "",
    ) = VisionAnalysisResult(
        labels = labels.map { DetectedLabel(it, 0.9f, 0) },
        objects = emptyList(),
        ocrText = ocrText,
        imageWidth = 100,
        imageHeight = 100,
    )

    @Test
    fun `observations list only what ML Kit detected`() {
        val report = DiagnosticsEngine.analyze(
            result = resultWith(labels = listOf("fan"), ocrText = "Model X200"),
            symptomText = "",
            aiStatus = DiagnosticsEngine.AiStatus.NotConfigured,
        )
        assertEquals(2, report.observations.size)
        assertTrue(report.observations.any { it.text.contains("fan") })
        assertTrue(report.observations.any { it.text.contains("Model X200") })
        assertTrue(report.observations.all { it.source.contains("ML Kit") })
    }

    @Test
    fun `user symptom is recorded as their description, not as a detection`() {
        val report = DiagnosticsEngine.analyze(
            result = resultWith(),
            symptomText = "it smells like burning",
            aiStatus = DiagnosticsEngine.AiStatus.NotConfigured,
        )
        assertEquals(1, report.observations.size)
        assertEquals("Your description", report.observations.first().source)
    }

    @Test
    fun `electrical hazard fires on wire label`() {
        val report = DiagnosticsEngine.analyze(
            result = resultWith(labels = listOf("wire", "cable")),
            symptomText = "",
            aiStatus = DiagnosticsEngine.AiStatus.NotConfigured,
        )
        assertEquals(1, report.hazards.size)
        assertEquals("Electrical", report.hazards.first().category)
        assertEquals(DiagnosticsEngine.HazardLevel.DANGER, report.hazards.first().level)
    }

    @Test
    fun `no hazard when nothing matches`() {
        val report = DiagnosticsEngine.analyze(
            result = resultWith(labels = listOf("chair")),
            symptomText = "",
            aiStatus = DiagnosticsEngine.AiStatus.NotConfigured,
        )
        assertTrue(report.hazards.isEmpty())
    }

    @Test
    fun `not configured means no hypothesis and generic steps only`() {
        val report = DiagnosticsEngine.analyze(
            result = resultWith(labels = listOf("fan")),
            symptomText = "",
            aiStatus = DiagnosticsEngine.AiStatus.NotConfigured,
        )
        assertNull(report.aiHypothesis)
        assertTrue(report.genericSteps.isNotEmpty())
        assertTrue(report.genericSteps.any { it.text.contains("switch it off", ignoreCase = true) })
    }

    @Test
    fun `configured status is carried through without inventing a hypothesis`() {
        val report = DiagnosticsEngine.analyze(
            result = resultWith(labels = listOf("fan")),
            symptomText = "",
            aiStatus = DiagnosticsEngine.AiStatus.Configured("Google Gemini"),
            aiHypothesis = null,
        )
        assertNull(report.aiHypothesis) // engine never fabricates one
        assertTrue(report.aiStatus is DiagnosticsEngine.AiStatus.Configured)
        assertEquals(
            "Google Gemini",
            (report.aiStatus as DiagnosticsEngine.AiStatus.Configured).providerDisplayName,
        )
    }

    @Test
    fun `a supplied hypothesis is kept verbatim`() {
        val report = DiagnosticsEngine.analyze(
            result = resultWith(labels = listOf("fan")),
            symptomText = "",
            aiStatus = DiagnosticsEngine.AiStatus.Configured("Google Gemini"),
            aiHypothesis = "The fan bearing may be worn.",
        )
        assertEquals("The fan bearing may be worn.", report.aiHypothesis)
    }

    @Test
    fun `hazard keywords also match OCR text`() {
        val report = DiagnosticsEngine.analyze(
            result = resultWith(ocrText = "HIGH VOLTAGE — do not open"),
            symptomText = "",
            aiStatus = DiagnosticsEngine.AiStatus.NotConfigured,
        )
        assertTrue(report.hazards.any { it.category == "Electrical" })
    }
}
