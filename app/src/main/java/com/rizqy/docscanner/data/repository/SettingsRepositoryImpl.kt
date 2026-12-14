package com.rizqy.docscanner.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rizqy.docscanner.domain.model.AppSettings
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.ScanQuality
import com.rizqy.docscanner.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = context.settingsDataStore.data
        .map { preferences -> preferences.toSettings() }
        .distinctUntilChanged()

    override suspend fun current(): AppSettings = settings.first()

    override suspend fun setQuality(quality: ScanQuality) {
        context.settingsDataStore.edit { it[Keys.QUALITY] = quality.name }
    }

    override suspend fun setDefaultFormat(format: ExportFormat) {
        context.settingsDataStore.edit { it[Keys.FORMAT] = format.name }
    }

    override suspend fun setDefaultFilter(filter: FilterType) {
        context.settingsDataStore.edit { it[Keys.FILTER] = filter.name }
    }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        quality = this[Keys.QUALITY]
            ?.let { runCatching { ScanQuality.valueOf(it) }.getOrNull() }
            ?: ScanQuality.MEDIUM,
        defaultFormat = this[Keys.FORMAT]
            ?.let { runCatching { ExportFormat.valueOf(it) }.getOrNull() }
            ?: ExportFormat.PDF,
        defaultFilter = this[Keys.FILTER]
            ?.let { runCatching { FilterType.valueOf(it) }.getOrNull() }
            ?: FilterType.ENHANCED,
    )

    private object Keys {
        val QUALITY = stringPreferencesKey("quality")
        val FORMAT = stringPreferencesKey("format")
        val FILTER = stringPreferencesKey("filter")
    }
}
