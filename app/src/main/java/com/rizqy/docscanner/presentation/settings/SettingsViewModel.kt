package com.rizqy.docscanner.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rizqy.docscanner.domain.model.AppSettings
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.ScanQuality
import com.rizqy.docscanner.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    fun setQuality(quality: ScanQuality) {
        viewModelScope.launch { repository.setQuality(quality) }
    }

    fun setDefaultFormat(format: ExportFormat) {
        viewModelScope.launch { repository.setDefaultFormat(format) }
    }

    fun setDefaultFilter(filter: FilterType) {
        viewModelScope.launch { repository.setDefaultFilter(filter) }
    }
}
