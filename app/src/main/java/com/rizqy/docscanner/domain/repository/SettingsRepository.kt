package com.rizqy.docscanner.domain.repository

import com.rizqy.docscanner.domain.model.AppSettings
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.ScanQuality
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun setQuality(quality: ScanQuality)
    suspend fun setDefaultFormat(format: ExportFormat)
    suspend fun setDefaultFilter(filter: FilterType)
}
