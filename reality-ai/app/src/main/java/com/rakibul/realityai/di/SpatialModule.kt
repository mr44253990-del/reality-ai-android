package com.rakibul.realityai.di

import com.rakibul.realityai.data.ai.AiProviderFactory
import com.rakibul.realityai.data.ai.AiProviderSource
import com.rakibul.realityai.data.local.AppDatabase
import com.rakibul.realityai.data.local.ChatMessageDao
import com.rakibul.realityai.data.local.KnowledgeEdgeDao
import com.rakibul.realityai.data.local.SpatialAnchorDao
import com.rakibul.realityai.domain.agents.Agent
import com.rakibul.realityai.domain.agents.AgentOrchestrator
import com.rakibul.realityai.domain.agents.AutomationAgent
import com.rakibul.realityai.domain.agents.DiagnosticAgent
import com.rakibul.realityai.domain.agents.MemoryAgent
import com.rakibul.realityai.domain.agents.ReasoningAgent
import com.rakibul.realityai.domain.agents.ResearchAgent
import com.rakibul.realityai.domain.agents.SpatialAgent
import com.rakibul.realityai.domain.agents.TranslationAgent
import com.rakibul.realityai.domain.agents.VisionAgent
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for the spatial / assistant / agents features.
 * The scaffold's [AppModule] already provides the database; this module
 * only adds the DAOs it did not cover, the AI provider source, and the
 * agent orchestrator with its eight agents.
 */
@Module
@InstallIn(SingletonComponent::class)
object SpatialModule {

    @Provides
    fun provideSpatialAnchorDao(database: AppDatabase): SpatialAnchorDao =
        database.spatialAnchorDao()

    @Provides
    fun provideChatMessageDao(database: AppDatabase): ChatMessageDao =
        database.chatMessageDao()

    @Provides
    fun provideKnowledgeEdgeDao(database: AppDatabase): KnowledgeEdgeDao =
        database.knowledgeEdgeDao()

    @Provides
    @Singleton
    fun provideAiProviderSource(factory: AiProviderFactory): AiProviderSource = factory

    @Provides
    @Singleton
    fun provideAgentOrchestrator(
        vision: VisionAgent,
        spatial: SpatialAgent,
        research: ResearchAgent,
        diagnostic: DiagnosticAgent,
        translation: TranslationAgent,
        memory: MemoryAgent,
        reasoning: ReasoningAgent,
        automation: AutomationAgent,
    ): AgentOrchestrator {
        val agents: List<Agent> = listOf(
            vision, spatial, research, diagnostic, translation, memory, reasoning, automation,
        )
        return AgentOrchestrator(agents = agents)
    }
}
