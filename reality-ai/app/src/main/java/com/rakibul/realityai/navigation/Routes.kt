package com.rakibul.realityai.navigation

/**
 * Route constants for the whole app. Feature subagents MUST use these
 * exact strings when navigating or registering their screens in
 * [NavGraph]; do not invent parallel route names.
 */
object Routes {
    // Seven top-level sections (bottom navigation).
    const val HOME = "home"
    const val SCANNER = "scanner"
    const val ASSISTANT = "assistant"
    const val SPATIAL = "spatial"
    const val MEMORY = "memory"
    const val EXPLORE = "explore"
    const val SETTINGS = "settings"

    // Feature destinations reached from Explore / Home shortcuts.
    const val IMAGE_INTELLIGENCE = "image_intelligence"
    const val TRANSLATOR = "translator"
    const val DIAGNOSTICS = "diagnostics"
    const val MODEL_VIEWER = "model_viewer"
    const val DOCUMENT_SCANNER = "document_scanner"
    const val HISTORY = "history"
    const val LEARNING = "learning"
    const val KNOWLEDGE_GRAPH = "knowledge_graph"
    const val AGENTS = "agents"
    const val DATABASE = "database"

    val topLevel: List<String> = listOf(
        HOME, SCANNER, ASSISTANT, SPATIAL, MEMORY, EXPLORE, SETTINGS,
    )
}
