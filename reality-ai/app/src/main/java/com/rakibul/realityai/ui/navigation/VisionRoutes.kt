package com.rakibul.realityai.ui.navigation

import android.net.Uri
import com.rakibul.realityai.navigation.Routes

/**
 * Vision-feature routes derived from the scaffold's [Routes]. Base route
 * names are never re-invented here; only parameterised sub-routes are
 * defined (memory detail, learning with a label argument).
 */
object VisionRoutes {
    /** Memory detail: "memory/{memoryId}" — a sub-route of [Routes.MEMORY]. */
    const val MEMORY_DETAIL = "memory/{memoryId}"

    /** Learning with optional arguments; bare "learning" matches via defaults. */
    const val LEARNING = "learning?label={label}&memoryId={memoryId}"

    fun memoryDetail(id: String): String = "memory/$id"

    fun learning(label: String, memoryId: String? = null): String {
        val encoded = Uri.encode(label)
        return if (memoryId != null) {
            "learning?label=$encoded&memoryId=$memoryId"
        } else {
            "learning?label=$encoded"
        }
    }
}
