package com.rakibul.realityai.data.vision

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared holder for the latest scanner result.
 *
 * The vision scanner publishes its most recent [VisionAnalysisResult] here
 * (call [publish] from the scanner screen / analyzer callback); the AI
 * assistant reads it as camera context, and the Vision agent reports it.
 * Nothing here fabricates a result: when no scan has happened yet the
 * value is null and every consumer must say so.
 */
@Singleton
class ScannerContextStore @Inject constructor() {
    private val _latest = MutableStateFlow<VisionAnalysisResult?>(null)
    val latest: StateFlow<VisionAnalysisResult?> = _latest.asStateFlow()

    fun publish(result: VisionAnalysisResult) {
        _latest.value = result
    }

    fun clear() {
        _latest.value = null
    }
}
