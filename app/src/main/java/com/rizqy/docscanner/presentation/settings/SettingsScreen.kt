package com.rizqy.docscanner.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rizqy.docscanner.BuildConfig
import com.rizqy.docscanner.R
import com.rizqy.docscanner.domain.model.ExportFormat
import com.rizqy.docscanner.domain.model.FilterType
import com.rizqy.docscanner.domain.model.ScanQuality
import com.rizqy.docscanner.presentation.editor.filterLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            SectionTitle(stringResource(R.string.settings_quality))
            ScanQuality.entries.forEach { quality ->
                OptionRow(
                    label = when (quality) {
                        ScanQuality.LOW -> stringResource(R.string.settings_quality_low)
                        ScanQuality.MEDIUM -> stringResource(R.string.settings_quality_medium)
                        ScanQuality.HIGH -> stringResource(R.string.settings_quality_high)
                    },
                    selected = settings.quality == quality,
                    onClick = { viewModel.setQuality(quality) },
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            SectionTitle(stringResource(R.string.settings_format))
            ExportFormat.entries.forEach { format ->
                OptionRow(
                    label = stringResource(
                        if (format == ExportFormat.PDF) R.string.save_format_pdf
                        else R.string.save_format_jpg,
                    ),
                    selected = settings.defaultFormat == format,
                    onClick = { viewModel.setDefaultFormat(format) },
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            SectionTitle(stringResource(R.string.settings_filter))
            FilterType.entries.forEach { filter ->
                OptionRow(
                    label = filterLabel(filter),
                    selected = settings.defaultFilter == filter,
                    onClick = { viewModel.setDefaultFilter(filter) },
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            SectionTitle(stringResource(R.string.settings_about))
            Text(
                text = stringResource(R.string.app_about),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
