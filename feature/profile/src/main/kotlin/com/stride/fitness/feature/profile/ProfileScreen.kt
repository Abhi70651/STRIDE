package com.stride.fitness.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stride.fitness.core.common.units.MetricFormatter
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.designsystem.component.LoadingState
import com.stride.fitness.core.designsystem.component.SectionHeader
import com.stride.fitness.core.designsystem.component.StrideCard
import com.stride.fitness.core.designsystem.component.StridePrimaryButton
import com.stride.fitness.core.designsystem.component.StrideScreenHeader
import com.stride.fitness.core.designsystem.icon.StrideIcon
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.core.designsystem.theme.StrideTheme
import com.stride.fitness.domain.model.UserProfile

@Composable
fun ProfileRoute(onOpenSettings: () -> Unit, modifier: Modifier = Modifier, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ProfileScreen(
        state = state,
        onFormChange = viewModel::onFormChange,
        onSave = viewModel::save,
        onUnitsChange = viewModel::setUnits,
        onVoiceCoachChange = viewModel::setVoiceCoach,
        onAutoPauseChange = viewModel::setAutoPause,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )
}

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onFormChange: (ProfileForm) -> Unit,
    onSave: () -> Unit,
    onUnitsChange: (UnitSystem) -> Unit,
    onVoiceCoachChange: (Boolean) -> Unit,
    onAutoPauseChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = StrideTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
    ) {
        StrideScreenHeader(
            title = stringResource(R.string.profile_title),
            action = {
                IconButton(onClick = onOpenSettings) {
                    StrideIcon(StrideIcons.Settings, contentDescription = stringResource(R.string.profile_open_settings))
                }
            },
        )
        if (state.isLoading) {
            LoadingState()
            return@Column
        }

        val form = state.form
        val distanceUnit = if (state.units == UnitSystem.METRIC) "km" else "mi"

        SectionHeader(stringResource(R.string.profile_section_about))
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            FormTextField(
                value = form.displayName,
                onValueChange = { onFormChange(form.copy(displayName = it)) },
                label = stringResource(R.string.profile_name),
                error = state.errors[FormField.NAME],
                keyboardType = KeyboardType.Text,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                FormTextField(
                    value = form.weightKg,
                    onValueChange = { onFormChange(form.copy(weightKg = it)) },
                    label = stringResource(R.string.profile_weight_kg),
                    error = state.errors[FormField.WEIGHT],
                    rangeHint = stringResource(R.string.profile_weight_range, UserProfile.WEIGHT_RANGE_KG.start.toInt(), UserProfile.WEIGHT_RANGE_KG.endInclusive.toInt()),
                    modifier = Modifier.weight(1f),
                )
                FormTextField(
                    value = form.heightCm,
                    onValueChange = { onFormChange(form.copy(heightCm = it)) },
                    label = stringResource(R.string.profile_height_cm),
                    error = state.errors[FormField.HEIGHT],
                    rangeHint = stringResource(R.string.profile_height_range, UserProfile.HEIGHT_RANGE_CM.start.toInt(), UserProfile.HEIGHT_RANGE_CM.endInclusive.toInt()),
                    modifier = Modifier.weight(1f),
                )
            }
            FormTextField(
                value = form.weeklyGoal,
                onValueChange = { onFormChange(form.copy(weeklyGoal = it)) },
                label = stringResource(R.string.profile_weekly_goal, distanceUnit),
                error = state.errors[FormField.GOAL],
                supporting = stringResource(R.string.profile_weekly_goal_hint),
                imeAction = ImeAction.Done,
            )
        }
        Spacer(Modifier.height(spacing.md))
        StridePrimaryButton(
            text = stringResource(
                when (state.saveStatus) {
                    SaveStatus.SAVING -> R.string.profile_saving
                    SaveStatus.SAVED -> R.string.profile_saved
                    else -> R.string.profile_save
                },
            ),
            onClick = onSave,
            enabled = state.saveStatus != SaveStatus.SAVING,
        )
        if (state.saveStatus == SaveStatus.FAILED) {
            Text(
                stringResource(R.string.profile_save_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = spacing.sm),
            )
        }

        SectionHeader(stringResource(R.string.profile_section_units))
        UnitsSelector(state.units, onUnitsChange)
        Text(
            stringResource(R.string.profile_split_distance, MetricFormatter.distance(state.splitDistanceM, state.units).toString()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.sm),
        )

        SectionHeader(stringResource(R.string.profile_section_preferences))
        StrideCard(Modifier.fillMaxWidth()) {
            SwitchRow(
                title = stringResource(R.string.profile_auto_pause),
                description = stringResource(R.string.profile_auto_pause_desc),
                checked = state.autoPause,
                onCheckedChange = onAutoPauseChange,
            )
            Spacer(Modifier.height(spacing.md))
            SwitchRow(
                title = stringResource(R.string.profile_voice_coach),
                description = stringResource(R.string.profile_voice_coach_desc),
                checked = state.voiceCoach,
                onCheckedChange = onVoiceCoachChange,
            )
        }
        Spacer(Modifier.height(spacing.lg))
    }
}

@Composable
internal fun UnitsSelector(units: UnitSystem, onUnitsChange: (UnitSystem) -> Unit) {
    val options = listOf(UnitSystem.METRIC to R.string.profile_units_metric, UnitSystem.IMPERIAL to R.string.profile_units_imperial)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (option, label) ->
            SegmentedButton(
                selected = units == option,
                onClick = { onUnitsChange(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) { Text(stringResource(label)) }
        }
    }
}

@Composable
private fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: FieldError?,
    modifier: Modifier = Modifier,
    rangeHint: String? = null,
    supporting: String? = null,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    imeAction: ImeAction = ImeAction.Next,
) {
    val errorText = when (error) {
        FieldError.INVALID_NUMBER -> stringResource(R.string.profile_error_number)
        FieldError.OUT_OF_RANGE -> rangeHint ?: stringResource(R.string.profile_error_range)
        FieldError.TOO_LONG -> stringResource(R.string.profile_error_name_length, UserProfile.MAX_NAME_LENGTH)
        null -> null
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = (errorText ?: supporting)?.let { text -> { Text(text) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun SwitchRow(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = StrideTheme.spacing.md)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // The whole row is the toggle target; the switch itself is decorative for accessibility.
        Switch(checked = checked, onCheckedChange = null)
    }
}
