package com.stride.fitness.feature.tracking.summary

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.tracking.calc.RouteThinner
import com.stride.fitness.domain.model.RoutePoint
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.repository.TrackingRepository
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.usecase.GetWorkoutByIdUseCase
import com.stride.fitness.feature.tracking.navigation.WorkoutSummaryDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface WorkoutSummaryUiState {
    data object Loading : WorkoutSummaryUiState
    data object NotFound : WorkoutSummaryUiState
    data object Error : WorkoutSummaryUiState
    data class Success(
        val workout: Workout,
        val splits: List<Split>,
        val route: List<RoutePoint>,
        val units: UnitSystem,
    ) : WorkoutSummaryUiState
}

/** Shows the stored workout exactly as saved; nothing is recomputed or estimated here. */
@HiltViewModel
class WorkoutSummaryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getWorkoutById: GetWorkoutByIdUseCase,
    private val trackingRepository: TrackingRepository,
    userProfileRepository: UserProfileRepository,
) : ViewModel() {

    private val workoutId = savedStateHandle.toRoute<WorkoutSummaryDestination>().workoutId
    private val loaded = MutableStateFlow<WorkoutSummaryUiState>(WorkoutSummaryUiState.Loading)

    val uiState: StateFlow<WorkoutSummaryUiState> = combine(
        loaded,
        userProfileRepository.observeProfile().map { it.preferredUnits }.catch { emit(UnitSystem.METRIC) },
    ) { state, units -> if (state is WorkoutSummaryUiState.Success) state.copy(units = units) else state }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutSummaryUiState.Loading)

    init {
        load()
    }

    fun load() {
        loaded.value = WorkoutSummaryUiState.Loading
        viewModelScope.launch {
            loaded.value = try {
                val detail = getWorkoutById(workoutId)
                if (detail == null) {
                    WorkoutSummaryUiState.NotFound
                } else {
                    val route = trackingRepository.getAcceptedPoints(workoutId).map { RoutePoint(it.latitude, it.longitude) }
                    WorkoutSummaryUiState.Success(
                        workout = detail.workout,
                        splits = detail.splits,
                        route = RouteThinner.thin(route, MAX_ROUTE_POINTS),
                        units = UnitSystem.METRIC,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                WorkoutSummaryUiState.Error
            }
        }
    }

    private companion object {
        const val MAX_ROUTE_POINTS = 500
    }
}
