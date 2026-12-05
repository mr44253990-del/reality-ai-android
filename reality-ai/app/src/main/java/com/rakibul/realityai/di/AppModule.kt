package com.rakibul.realityai.di

import android.content.Context
import androidx.room.Room
import com.rakibul.realityai.data.local.AppDatabase
import com.rakibul.realityai.data.local.KnowledgeDao
import com.rakibul.realityai.data.local.MemoryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for singleton data dependencies. [SettingsStore] and
 * [CryptoHelper] have @Inject constructors and need no provider here.
 * Feature subagents add their own repositories through their own
 * modules; they must not duplicate these database providers.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context,
    ): AppDatabase = Room.databaseBuilder(
        context,
        AppDatabase::class.java,
        "reality_ai.db",
    ).addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
        .build()

    @Provides
    fun provideMemoryDao(database: AppDatabase): MemoryDao = database.memoryDao()

    @Provides
    fun provideKnowledgeDao(database: AppDatabase): KnowledgeDao = database.knowledgeDao()
}
