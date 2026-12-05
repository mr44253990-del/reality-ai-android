package com.rakibul.realityai.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rakibul.realityai.ui.agents.AgentsScreen
import com.rakibul.realityai.ui.assistant.AssistantScreen
import com.rakibul.realityai.ui.components.GlassButton
import com.rakibul.realityai.ui.components.GlassCard
import com.rakibul.realityai.ui.components.SectionHeader
import com.rakibul.realityai.ui.knowledge.KnowledgeGraphScreen
import com.rakibul.realityai.ui.database.DatabaseScreen
import com.rakibul.realityai.ui.diagnostics.DiagnosticsScreen
import com.rakibul.realityai.ui.documents.DocumentScannerScreen
import com.rakibul.realityai.ui.explore.ExploreScreen
import com.rakibul.realityai.ui.history.HistoryScreen
import com.rakibul.realityai.ui.home.HomeScreen
import com.rakibul.realityai.ui.image.ImageIntelligenceScreen
import com.rakibul.realityai.ui.learning.LearningScreen
import com.rakibul.realityai.ui.memory.MemoryDetailScreen
import com.rakibul.realityai.ui.memory.MemoryListScreen
import com.rakibul.realityai.ui.navigation.VisionRoutes
import com.rakibul.realityai.ui.scanner.ScannerScreen
import com.rakibul.realityai.ui.settings.SettingsScreen
import com.rakibul.realityai.ui.spatial.SpatialScreen
import com.rakibul.realityai.ui.translator.TranslatorScreen
import com.rakibul.realityai.ui.viewer.ModelViewerScreen

/**
 * App navigation. Home, Explore and Settings are implemented in the
 * scaffold. The vision destinations (scanner, memory, image intelligence,
 * translator, diagnostics, document scanner, history, learning, database)
 * are implemented by the vision subagent; other destinations are owned by
 * their respective feature subagents.
 */
@Composable
fun NavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
    ) {
        composable(Routes.HOME) {
            HomeScreen(onNavigate = { route -> navController.navigate(route) })
        }
        composable(Routes.SCANNER) {
            ScannerScreen()
        }
        composable(Routes.ASSISTANT) {
            AssistantScreen(
                onNavigateToSettings = { navController.navigate(Routes.SETTINGS) },
                onNavigateToScanner = { navController.navigate(Routes.SCANNER) },
            )
        }
        composable(Routes.SPATIAL) {
            SpatialScreen()
        }
        composable(Routes.MEMORY) {
            MemoryListScreen(
                onOpenMemory = { id -> navController.navigate(VisionRoutes.memoryDetail(id)) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
            )
        }
        composable(
            route = VisionRoutes.MEMORY_DETAIL,
            arguments = listOf(navArgument("memoryId") { type = NavType.StringType }),
        ) {
            MemoryDetailScreen(
                onBack = { navController.popBackStack() },
                onLearnAbout = { label, memoryId ->
                    navController.navigate(VisionRoutes.learning(label, memoryId))
                },
            )
        }
        composable(Routes.EXPLORE) {
            ExploreScreen(onNavigate = { route -> navController.navigate(route) })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen()
        }
        composable(Routes.IMAGE_INTELLIGENCE) {
            ImageIntelligenceScreen(
                onOpenMemory = { id -> navController.navigate(VisionRoutes.memoryDetail(id)) },
                onLearnAbout = { label -> navController.navigate(VisionRoutes.learning(label)) },
            )
        }
        composable(Routes.TRANSLATOR) {
            TranslatorScreen()
        }
        composable(Routes.DIAGNOSTICS) {
            DiagnosticsScreen()
        }
        composable(Routes.MODEL_VIEWER) {
            ModelViewerScreen()
        }
        composable(Routes.DOCUMENT_SCANNER) {
            DocumentScannerScreen(
                onSaved = { id -> navController.navigate(VisionRoutes.memoryDetail(id)) },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                onOpenMemory = { id -> navController.navigate(VisionRoutes.memoryDetail(id)) },
            )
        }
        composable(
            route = VisionRoutes.LEARNING,
            arguments = listOf(
                navArgument("label") { type = NavType.StringType; defaultValue = "" },
                navArgument("memoryId") { type = NavType.StringType; defaultValue = "" },
            ),
        ) {
            LearningScreen(
                onOpenScanner = { navController.navigate(Routes.SCANNER) },
                onOpenMemory = { id -> navController.navigate(VisionRoutes.memoryDetail(id)) },
            )
        }
        composable(Routes.KNOWLEDGE_GRAPH) {
            KnowledgeGraphScreen()
        }
        composable(Routes.AGENTS) {
            AgentsScreen()
        }
        composable(Routes.DATABASE) {
            DatabaseScreen()
        }
    }
}

@Composable
fun PendingFeatureScreen(
    title: String,
    description: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(modifier = Modifier.padding(4.dp)) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionHeader(title = title)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GlassButton(text = "Go back", onClick = onBack)
            }
        }
    }
}
