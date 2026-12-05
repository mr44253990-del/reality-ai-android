package com.rakibul.realityai.di

import com.rakibul.realityai.data.local.AppDatabase
import com.rakibul.realityai.data.memory.VisualMemoryDao
import com.rakibul.realityai.data.vision.MlKitVisionAnalyzer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for the vision / memory / translation / diagnostics features.
 *
 * NOTE: [AppDatabase] and the scaffold DAOs are provided by the scaffold's
 * [AppModule] — they must NOT be duplicated here (duplicate bindings fail
 * the Hilt build). Only the vision-owned DAO and the ML Kit analyzer are
 * provided here. Repositories and services with @Inject constructors need
 * no provider.
 */
@Module
@InstallIn(SingletonComponent::class)
object VisionModule {

    @Provides
    fun provideVisualMemoryDao(database: AppDatabase): VisualMemoryDao =
        database.visualMemoryDao()

    @Provides
    @Singleton
    fun provideVisionAnalyzer(): MlKitVisionAnalyzer = MlKitVisionAnalyzer()
}
