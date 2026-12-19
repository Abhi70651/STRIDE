package com.stride.fitness.feature.profile

import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.testing.FakeSettingsRepository
import com.stride.fitness.core.testing.FakeUserProfileRepository
import com.stride.fitness.core.testing.MainDispatcherRule
import com.stride.fitness.domain.model.AppSettings
import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.usecase.UpdateUserProfileUseCaseImpl
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val profiles = FakeUserProfileRepository(UserProfile(displayName = "Sam", weightKg = 70.0))
    private val settings = FakeSettingsRepository(AppSettings(weeklyDistanceGoalM = 20_000.0))

    private fun viewModel() = ProfileViewModel(profiles, settings, UpdateUserProfileUseCaseImpl(profiles))

    @Test
    fun `form is pre-filled from storage`() = runTest {
        val form = viewModel().uiState.value.form
        assertEquals("Sam", form.displayName)
        assertEquals("70", form.weightKg)
        assertEquals("", form.heightCm)
        assertEquals("20", form.weeklyGoal)
    }

    @Test
    fun `invalid input shows field errors and saves nothing`() = runTest {
        val vm = viewModel()
        vm.onFormChange(vm.uiState.value.form.copy(weightKg = "abc", heightCm = "500"))
        vm.save()

        val errors = vm.uiState.value.errors
        assertEquals(FieldError.INVALID_NUMBER, errors[FormField.WEIGHT])
        assertEquals(FieldError.OUT_OF_RANGE, errors[FormField.HEIGHT])
        assertEquals(70.0, profiles.profile.value.weightKg)
    }

    @Test
    fun `valid form is saved, accepting comma decimals`() = runTest {
        val vm = viewModel()
        vm.onFormChange(vm.uiState.value.form.copy(displayName = " Alex ", weightKg = "68,5", heightCm = "", weeklyGoal = ""))
        vm.save()

        assertEquals(SaveStatus.SAVED, vm.uiState.value.saveStatus)
        assertEquals("Alex", profiles.profile.value.displayName)
        assertEquals(68.5, profiles.profile.value.weightKg)
        assertNull(profiles.profile.value.heightCm)
        assertNull(settings.settings.value.weeklyDistanceGoalM)
    }

    @Test
    fun `switching to imperial converts the goal draft and the split distance`() = runTest {
        val vm = viewModel()
        vm.setUnits(UnitSystem.IMPERIAL)

        assertEquals(UnitSystem.IMPERIAL, profiles.profile.value.preferredUnits)
        assertEquals(1_609.344, profiles.profile.value.splitDistanceM, 1e-9)
        assertEquals("12.4", vm.uiState.value.form.weeklyGoal) // 20 km ≈ 12.4 mi

        vm.save()
        // 12.4 mi saved back as metres
        assertEquals(19_955.87, settings.settings.value.weeklyDistanceGoalM!!, 0.01)
    }

    @Test
    fun `number formatting drops trailing zeros`() {
        assertEquals("70", ProfileViewModel.formatNumber(70.0))
        assertEquals("68.5", ProfileViewModel.formatNumber(68.5))
        assertEquals("12.4", ProfileViewModel.formatNumber(12.427))
        assertTrue(ProfileViewModel.parseForm(ProfileForm(weeklyGoal = "0"), UnitSystem.METRIC).errors.containsKey(FormField.GOAL))
    }
}
