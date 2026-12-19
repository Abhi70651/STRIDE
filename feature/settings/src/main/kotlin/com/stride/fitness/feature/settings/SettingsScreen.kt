package com.stride.fitness.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.designsystem.component.ErrorState
import com.stride.fitness.core.designsystem.component.LoadingState
import com.stride.fitness.core.designsystem.component.SectionHeader
import com.stride.fitness.core.designsystem.component.StrideCard
import com.stride.fitness.core.designsystem.component.StrideScreenHeader
import com.stride.fitness.core.designsystem.component.StrideSecondaryButton
import com.stride.fitness.core.designsystem.icon.StrideIcon
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.core.designsystem.theme.StrideTheme
import com.stride.fitness.domain.model.ThemePreference

@Composable
fun SettingsRoute(
    appVersion: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(state, appVersion, onBack, viewModel::setTheme, viewModel::setUnits, modifier)
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    appVersion: String,
    onBack: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUnitsChange: (UnitSystem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = StrideTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
    ) {
        StrideScreenHeader(title = stringResource(R.string.settings_title), onBack = onBack)
        when (state) {
            SettingsUiState.Loading -> LoadingState()
            SettingsUiState.Error -> ErrorState(stringResource(R.string.settings_error))
            is SettingsUiState.Success -> {
                SectionHeader(stringResource(R.string.settings_appearance))
                RadioGroup(
                    options = listOf(
                        ThemePreference.SYSTEM to R.string.settings_theme_system,
                        ThemePreference.LIGHT to R.string.settings_theme_light,
                        ThemePreference.DARK to R.string.settings_theme_dark,
                    ),
                    selected = state.theme,
                    onSelect = onThemeChange,
                )
                SectionHeader(stringResource(R.string.settings_units))
                RadioGroup(
                    options = listOf(
                        UnitSystem.METRIC to R.string.settings_units_metric,
                        UnitSystem.IMPERIAL to R.string.settings_units_imperial,
                    ),
                    selected = state.units,
                    onSelect = onUnitsChange,
                )
            }
        }

        SectionHeader(stringResource(R.string.settings_privacy))
        StrideCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StrideIcon(StrideIcons.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(spacing.sm))
                Text(stringResource(R.string.settings_privacy_headline), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(spacing.sm))
            listOf(
                R.string.settings_privacy_local,
                R.string.settings_privacy_account,
                R.string.settings_privacy_tracking,
                R.string.settings_privacy_location,
            ).forEach { line ->
                Text(
                    "• " + stringResource(line),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing.xxs),
                )
            }
        }

        SectionHeader(stringResource(R.string.settings_backup))
        StrideCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_backup_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(spacing.xs))
            Text(
                stringResource(R.string.settings_backup_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(spacing.md))
            StrideSecondaryButton(
                text = stringResource(R.string.settings_backup_unavailable),
                onClick = {},
                enabled = false,
                leadingIcon = StrideIcons.CloudUpload,
            )
        }

        Text(
            stringResource(R.string.settings_version, appVersion),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.xl, bottom = spacing.md),
        )
    }
}

@Composable
private fun <T> RadioGroup(options: List<Pair<T, Int>>, selected: T, onSelect: (T) -> Unit) {
    StrideCard(Modifier.fillMaxWidth(), contentPadding = 8.dp) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            options.forEach { (value, label) -> RadioRow(label, value == selected) { onSelect(value) } }
        }
    }
}

@Composable
private fun RadioRow(@StringRes label: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.onSurface),
        )
    }
}
