package com.rakibul.realityai.domain.diagnostics

import com.rakibul.realityai.data.vision.VisionAnalysisResult

/**
 * Diagnostic Intelligence — pure logic, no Android dependencies.
 *
 * The report strictly separates what was OBSERVED from what is HYPOTHESISED:
 * - CONFIRMED OBSERVATION: only things ML Kit actually detected, each with
 *   its confidence. Never invented, never overstated.
 * - AI HYPOTHESIS: present only when an AI provider is configured in
 *   Settings ([AiStatus.Configured]); otherwise the report says plainly
 *   that no AI provider is configured and offers generic troubleshooting
 *   steps only. The hypothesis text itself is filled by the assistant
 *   feature when it calls this engine with a provider — this engine never
 *   fabricates a diagnosis.
 */
object DiagnosticsEngine {

    enum class HazardLevel { CAUTION, WARNING, DANGER }

    data class Observation(
        val text: String,
        val confidence: Float?,
        val source: String,
    )

    data class HazardWarning(
        val level: HazardLevel,
        val category: String,
        val message: String,
    )

    data class DiagnosisStep(
        val id: String,
        val text: String,
    )

    sealed interface AiStatus {
        data object NotConfigured : AiStatus
        data class Configured(val providerDisplayName: String) : AiStatus
    }

    data class DiagnosticReport(
        val observations: List<Observation>,
        val hazards: List<HazardWarning>,
        val genericSteps: List<DiagnosisStep>,
        val aiStatus: AiStatus,
        /** Filled by the assistant feature when a provider is configured; null otherwise. */
        val aiHypothesis: String?,
        val generatedAtMillis: Long = System.currentTimeMillis(),
    )

    private data class HazardRule(
        val category: String,
        val level: HazardLevel,
        val keywords: List<String>,
        val message: String,
    )

    private val hazardRules = listOf(
        HazardRule(
            category = "Electrical",
            level = HazardLevel.DANGER,
            keywords = listOf("wire", "cable", "outlet", "socket", "plug", "switch", "breaker", "fuse", "high voltage", "electrical", "battery", "charger"),
            message = "Electrical parts were detected. Switch the power off at the breaker before touching anything, and do not touch exposed wires or wet components.",
        ),
        HazardRule(
            category = "Heat / fire",
            level = HazardLevel.DANGER,
            keywords = listOf("fire", "flame", "stove", "heater", "oven", "burner", "smoke"),
            message = "A heat or fire source was detected. Keep flammable material away, do not leave it unattended, and let hot surfaces cool before handling.",
        ),
        HazardRule(
            category = "Mechanical",
            level = HazardLevel.WARNING,
            keywords = listOf("fan", "blade", "motor", "gear", "saw", "drill", "engine"),
            message = "Moving mechanical parts were detected. Keep fingers, hair and loose clothing away while it is powered, and unplug it before clearing a jam.",
        ),
        HazardRule(
            category = "Chemical",
            level = HazardLevel.WARNING,
            keywords = listOf("chemical", "acid", "bleach", "cleaner", "detergent", "spray", "paint", "solvent"),
            message = "A chemical container was detected. Read the label first, wear gloves, keep it away from eyes and mouth, and never mix cleaners.",
        ),
        HazardRule(
            category = "Sharp / glass",
            level = HazardLevel.CAUTION,
            keywords = listOf("knife", "scissors", "glass", "blade", "sharp"),
            message = "A sharp object or glass was detected. Handle it by the safe edge, keep it away from children, and sweep up any broken pieces.",
        ),
    )

    private val genericSteps = listOf(
        DiagnosisStep("power", "If it is powered, switch it off and unplug it before inspecting."),
        DiagnosisStep("look", "Look closely for damage: cracks, burns, loose parts, leaks or swelling."),
        DiagnosisStep("smell", "Notice any unusual smell (burning, gas, chemical). If you smell gas, leave the area and call for help — do not switch anything on or off."),
        DiagnosisStep("manual", "Check the product manual or the label on the device for its own troubleshooting steps."),
        DiagnosisStep("photo", "Take a clear photo of the problem area and the model/serial label — a repair shop will ask for these."),
        DiagnosisStep("help", "If you are unsure or the hazard warning above applies, ask a qualified technician instead of opening the device."),
    )

    fun analyze(
        result: VisionAnalysisResult,
        symptomText: String,
        aiStatus: AiStatus,
        aiHypothesis: String? = null,
    ): DiagnosticReport {
        val observations = buildList {
            result.labels.forEach { label ->
                add(Observation("Saw: ${label.text}", label.confidence, "Image labeling (ML Kit, on-device)"))
            }
            result.objects.forEach { obj ->
                obj.label?.let { label ->
                    add(Observation("Object: $label", obj.confidence, "Object detection (ML Kit, on-device)"))
                }
            }
            if (result.ocrText.isNotBlank()) {
                add(Observation("Text on it: \"${result.ocrText.take(200)}\"", null, "Text recognition (ML Kit, on-device)"))
            }
            if (symptomText.isNotBlank()) {
                add(Observation("You reported: \"$symptomText\"", null, "Your description"))
            }
        }

        val haystack = (
            result.labels.map { it.text } +
                result.objects.mapNotNull { it.label } +
                result.ocrText
            ).joinToString(" ").lowercase() + " " + symptomText.lowercase()

        val hazards = hazardRules.filter { rule ->
            rule.keywords.any { keyword -> haystack.contains(keyword) }
        }.map { rule -> HazardWarning(rule.level, rule.category, rule.message) }

        val hypothesis = when (aiStatus) {
            is AiStatus.Configured -> aiHypothesis // may be null until the assistant fills it in
            AiStatus.NotConfigured -> null
        }

        return DiagnosticReport(
            observations = observations,
            hazards = hazards,
            genericSteps = genericSteps,
            aiStatus = aiStatus,
            aiHypothesis = hypothesis,
        )
    }
}
