package com.rizqy.docscanner.di

import android.content.Context
import androidx.room.Room
import com.rizqy.docscanner.data.local.AppDatabase
import com.rizqy.docscanner.data.local.DocumentDao
import com.rizqy.docscanner.data.ocr.MlKitTextRecognizer
import com.rizqy.docscanner.data.repository.DocumentRepositoryImpl
import com.rizqy.docscanner.data.repository.SettingsRepositoryImpl
import com.rizqy.docscanner.data.scanner.MlKitDocumentScanner
import com.rizqy.docscanner.domain.ocr.TextRecognizerService
import com.rizqy.docscanner.domain.repository.DocumentRepository
import com.rizqy.docscanner.domain.repository.SettingsRepository
import com.rizqy.docscanner.domain.scanner.DocumentScanner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "docscanner.db").build()

    @Provides
    fun provideDocumentDao(database: AppDatabase): DocumentDao = database.documentDao()

    @Provides
    @Singleton
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun provideDocumentRepository(impl: DocumentRepositoryImpl): DocumentRepository = impl

    @Provides
    @Singleton
    fun provideSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository = impl

    @Provides
    @Singleton
    fun provideDocumentScanner(impl: MlKitDocumentScanner): DocumentScanner = impl

    @Provides
    @Singleton
    fun provideTextRecognizer(impl: MlKitTextRecognizer): TextRecognizerService = impl
}
