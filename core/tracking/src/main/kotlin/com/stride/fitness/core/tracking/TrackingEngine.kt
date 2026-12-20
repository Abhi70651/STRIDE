package com.stride.fitness.core.tracking

import com.stride.fitness.core.common.coroutines.ApplicationScope
import com.stride.fitness.core.tracking.calc.CalorieEstimator
import com.stride.fitness.core.tracking.calc.PaceCalculator
import com.stride.fitness.core.tracking.coach.AudioCoach
import com.stride.fitness.core.tracking.coach.WorkoutMilestone
import com.stride.fitness.core.tracking.model.GpsSignal
import com.stride.fitness.core.tracking.model.GpsStatus
import com.stride.fitness.core.tracking.model.LiveMetrics
import com.stride.fitness.core.tracking.model.LocationEvent
import com.stride.fitness.core.tracking.model.TrackingError
import com.stride.fitness.core.tracking.model.TrackingState
import com.stride.fitness.core.tracking.model.TrackingStatus
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.LocationPoint
import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.model.WorkoutStatus
import com.stride.fitness.domain.repository.TrackingRepository
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.usecase.RecalculatePersonalRecords
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The GPS tracking engine: one per process, independent of any screen.
 *
 * - Commands ([start], [pause], [resume], [finish], [discard], [recoverUnfinished]) are queued and
 *   executed strictly in order, so a quick pause-resume or a double "finish" cannot interleave.
 * - Location events and the 1 s timer tick share one lock with the commands.
 * - Fixes are filtered and turned into metrics by [WorkoutMetricsAccumulator]; every evaluated
 *   fix (accepted or rejected) is persisted in batches together with a progress snapshot, so a
 *   session survives process death and can be recovered (paused) on the next launch.
 * - Completion turns the IN_PROGRESS row into a COMPLETED workout in one transaction, exactly once.
 *
 * The Android foreground service owns the engine's lifetime on the platform side: it starts
 * sessions and stops itself when the engine is no longer recording.
 */
@Singleton
class TrackingEngine @Inject constructor(
    private val locationProvider: LocationProvider,
    private val trackingRepository: TrackingRepository,
    private val userProfileRepository: UserProfileRepository,
    private val recalculatePersonalRecords: RecalculatePersonalRecords,
    private val monotonicClock: MonotonicClock,
    private val wallClock: Clock,
    private val audioCoach: AudioCoach,
    private val config: TrackingConfig,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private class Session(
        val workoutId: Long,
        val activityType: ActivityType,
        val startTime: Instant,
        val weightKg: Double?,
        val metrics: WorkoutMetricsAccumulator,
    )

    private class Command(val block: suspend () -> Unit, val done: CompletableJob)

    private val mutex = Mutex()
    private val commands = Channel<Command>(Channel.UNLIMITED)
    private val stateManager = WorkoutStateManager(monotonicClock)

    private var session: Session? = null
    private val pendingPoints = ArrayList<LocationPoint>()
    private var lastPersistNanos = 0L
    private var locationJob: Job? = null
    private var tickerJob: Job? = null
    private var lastFixNanos: Long? = null
    private var gps = GpsStatus()
    private var isRecovered = false
    private var error: TrackingError? = null
    private var completedWorkoutId: Long? = null
    private var recoveryChecked = false

    private val _state = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = _state.asStateFlow()

    init {
        scope.launch {
            for (command in commands) {
                try {
                    mutex.withLock { command.block() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A failing command must not stop the queue; its state change is simply skipped.
                } finally {
                    command.done.complete()
                }
            }
        }
    }

    // ---- Public commands (fire-and-forget; the returned Job completes when the command ran) ----

    fun start(activityType: ActivityType): Job = enqueue { startLocked(activityType) }

    fun pause(): Job = enqueue { pauseLocked() }

    fun resume(): Job = enqueue { resumeLocked() }

    fun finish(): Job = enqueue { finishLocked() }

    /** Deletes the current session without saving it. */
    fun discard(): Job = enqueue { discardLocked() }

    /** Loads an unfinished session left by a dead process (paused, GPS off). Runs once per process. */
    fun recoverUnfinished(): Job = enqueue { recoverLocked() }

    /** The UI has shown the saved workout; return to IDLE. */
    fun acknowledgeCompletion(): Job = enqueue {
        if (stateManager.status == TrackingStatus.FINISHED) resetLocked()
    }

    fun clearError(): Job = enqueue {
        error = null
        publish()
    }

    /** The foreground service is going away: release the GPS listener and keep the session paused. */
    fun onServiceStopped(): Job = enqueue {
        if (stateManager.status == TrackingStatus.ACTIVE) pauseLocked()
        stopLocationUpdates()
        publish()
    }

    private fun enqueue(block: suspend () -> Unit): Job {
        val done = Job()
        commands.trySend(Command(block, done))
        return done
    }

    // ---- Command implementations (always called with the lock held) ----

    private suspend fun startLocked(activityType: ActivityType) {
        when (stateManager.status) {
            // A session already exists: never create a second one (double tap, repeated intent).
            TrackingStatus.ACTIVE, TrackingStatus.PAUSED, TrackingStatus.FINISHING -> return
            TrackingStatus.FINISHED -> resetLocked()
            TrackingStatus.IDLE -> Unit
        }
        error = null
        if (!locationProvider.hasPreciseLocationPermission()) return fail(TrackingError.PERMISSION_DENIED)
        if (!locationProvider.isLocationEnabled()) return fail(TrackingError.GPS_DISABLED)

        val profile = attempt { userProfileRepository.observeProfile().first() }.getOrDefault(UserProfile())
        val startTime = wallClock.instant()
        val workoutId = attempt { trackingRepository.createInProgressWorkout(activityType, startTime) }
            .getOrElse { return fail(TrackingError.START_FAILED) }

        val newSession = Session(
            workoutId = workoutId,
            activityType = activityType,
            startTime = startTime,
            weightKg = profile.weightKg,
            metrics = newAccumulator(activityType, profile),
        )
        session = newSession
        recoveryChecked = true
        isRecovered = false
        completedWorkoutId = null
        pendingPoints.clear()
        stateManager.start()
        newSession.metrics.startSegment()
        resetGps()
        lastPersistNanos = monotonicClock.elapsedRealtimeNanos()
        startLocationUpdates()
        startTicker()
        audioCoach.announceMilestone(WorkoutMilestone.STARTED, currentMetrics())
        publish()
    }

    private suspend fun pauseLocked() {
        if (!stateManager.pause()) return
        persistLocked()
        audioCoach.announceMilestone(WorkoutMilestone.PAUSED, currentMetrics())
        publish()
    }

    private suspend fun resumeLocked() {
        val current = session ?: return
        if (stateManager.status != TrackingStatus.PAUSED) return
        if (!locationProvider.hasPreciseLocationPermission()) return fail(TrackingError.PERMISSION_DENIED)
        stateManager.resume()
        current.metrics.startSegment()
        isRecovered = false
        error = null
        if (locationJob?.isActive != true) resetGps()
        startLocationUpdates()
        startTicker()
        persistLocked()
        audioCoach.announceMilestone(WorkoutMilestone.RESUMED, currentMetrics())
        publish()
    }

    private suspend fun finishLocked() {
        val current = session ?: return
        if (!stateManager.beginFinish()) return // already finishing/finished: never save twice
        stopLocationUpdates()
        stopTicker()
        publish()

        val elapsedMs = stateManager.elapsedMs()
        val saved = attempt {
            flushPoints(current)
            val now = wallClock.instant()
            val workout = buildWorkout(
                current,
                elapsedMs = elapsedMs,
                status = WorkoutStatus.COMPLETED,
                endTime = if (now.isBefore(current.startTime)) current.startTime else now,
            )
            val changed = trackingRepository.completeWorkout(workout, current.metrics.finalSplits(elapsedMs))
            // Records are derived data: a failure here must not lose the workout itself.
            if (changed) attempt { recalculatePersonalRecords(current.activityType) }
        }
        if (saved.isSuccess) {
            stateManager.markFinished()
            completedWorkoutId = current.workoutId
            error = null
            audioCoach.announceMilestone(WorkoutMilestone.FINISHED, currentMetrics())
        } else {
            stateManager.finishFailed()
            error = TrackingError.SAVE_FAILED
        }
        publish()
    }

    private suspend fun discardLocked() {
        val current = session ?: return
        if (stateManager.status != TrackingStatus.ACTIVE && stateManager.status != TrackingStatus.PAUSED) return
        stopLocationUpdates()
        stopTicker()
        attempt { trackingRepository.discardUnfinishedWorkout(current.workoutId) }
        resetLocked()
    }

    private suspend fun recoverLocked() {
        if (recoveryChecked || stateManager.status != TrackingStatus.IDLE) return
        recoveryChecked = true
        val workout = attempt { trackingRepository.findUnfinishedWorkout() }.getOrNull() ?: return
        val points = attempt { trackingRepository.getPoints(workout.id) }.getOrDefault(emptyList())
        val profile = attempt { userProfileRepository.observeProfile().first() }.getOrDefault(UserProfile())

        val metrics = newAccumulator(workout.activityType, profile)
        points.forEach(metrics::replay)
        val lastPointMs = points.maxOfOrNull { it.activeElapsedMs ?: 0L } ?: 0L

        session = Session(workout.id, workout.activityType, workout.startTime, profile.weightKg, metrics)
        stateManager.restorePaused(maxOf(workout.durationMs, lastPointMs))
        isRecovered = true
        gps = GpsStatus()
        persistLocked()
        publish()
    }

    private fun resetLocked() {
        stopLocationUpdates()
        stopTicker()
        stateManager.reset()
        session = null
        pendingPoints.clear()
        isRecovered = false
        error = null
        completedWorkoutId = null
        resetGps()
        publish()
    }

    private fun fail(reason: TrackingError) {
        error = reason
        publish()
    }

    // ---- Location ----

    private fun startLocationUpdates() {
        if (locationJob?.isActive == true) return // exactly one platform subscription
        locationJob = scope.launch {
            try {
                locationProvider.locationUpdates(config.location).collect { event ->
                    mutex.withLock { onLocationEvent(event) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                mutex.withLock { onLocationFailure(TrackingError.PERMISSION_DENIED) }
            } catch (e: Exception) {
                mutex.withLock { onLocationFailure(TrackingError.LOCATION_UNAVAILABLE) }
            }
        }
    }

    private fun stopLocationUpdates() {
        locationJob?.cancel()
        locationJob = null
    }

    private suspend fun onLocationFailure(reason: TrackingError) {
        locationJob = null
        error = reason
        // Without location the timer would run with no distance: pause instead of recording garbage.
        if (stateManager.pause()) persistLocked()
        publish()
    }

    private suspend fun onLocationEvent(event: LocationEvent) {
        when (event) {
            is LocationEvent.Fix -> onFix(event)
            LocationEvent.ProviderDisabled -> gps = GpsStatus(GpsSignal.DISABLED, null)
            LocationEvent.ProviderEnabled -> {
                gps = GpsStatus(GpsSignal.SEARCHING, null)
                lastFixNanos = null
            }
        }
        publish()
    }

    private suspend fun onFix(event: LocationEvent.Fix) {
        val sample = event.sample
        val wasLost = gps.signal == GpsSignal.LOST
        lastFixNanos = monotonicClock.elapsedRealtimeNanos()
        gps = GpsStatus(signalFor(sample.horizontalAccuracyM), sample.horizontalAccuracyM)
        if (wasLost) audioCoach.announceMilestone(WorkoutMilestone.GPS_SIGNAL_RESTORED, currentMetrics())

        val current = session ?: return
        if (stateManager.status != TrackingStatus.ACTIVE) return
        // Fixes taken before the current resume (stale/buffered) must not add time or distance.
        val activeMs = stateManager.activeElapsedAt(sample.elapsedRealtimeNanos) ?: return

        val outcome = current.metrics.onSample(sample, activeMs)
        outcome.point?.let(pendingPoints::add)
        if (outcome.newSplits.isNotEmpty()) {
            val metrics = currentMetrics()
            outcome.newSplits.forEach { audioCoach.announceDistance(it, metrics.distanceM, metrics.elapsedMs) }
            audioCoach.announcePace(metrics.currentPaceSecKm, metrics.averagePaceSecKm)
        }
        if (pendingPoints.size >= config.persistBatchSize) persistLocked()
    }

    private fun signalFor(accuracyM: Float?): GpsSignal {
        val filter = GpsFilterConfig.forActivity(session?.activityType ?: ActivityType.RUNNING)
        return when {
            accuracyM == null -> GpsSignal.POOR
            accuracyM <= filter.preferredAccuracyM -> GpsSignal.GOOD
            accuracyM <= filter.maxAccuracyM -> GpsSignal.FAIR
            else -> GpsSignal.POOR
        }
    }

    private fun resetGps() {
        gps = GpsStatus()
        lastFixNanos = null
    }

    // ---- Timer ----

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                delay(config.tickIntervalMs)
                mutex.withLock { onTick() }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private suspend fun onTick() {
        if (stateManager.status != TrackingStatus.ACTIVE && stateManager.status != TrackingStatus.PAUSED) return
        val now = monotonicClock.elapsedRealtimeNanos()
        val lastFix = lastFixNanos
        if (lastFix != null && gps.signal != GpsSignal.DISABLED && gps.signal != GpsSignal.LOST &&
            (now - lastFix) / 1_000_000 >= config.signalLostAfterMs
        ) {
            gps = gps.copy(signal = GpsSignal.LOST)
            audioCoach.announceMilestone(WorkoutMilestone.GPS_SIGNAL_LOST, currentMetrics())
        }
        if (stateManager.status == TrackingStatus.ACTIVE && (now - lastPersistNanos) / 1_000_000 >= config.persistIntervalMs) {
            persistLocked()
        }
        publish()
    }

    // ---- Persistence ----

    /** Writes pending points and a progress snapshot. Failures are retried on the next interval. */
    private suspend fun persistLocked() {
        val current = session ?: return
        val status = when (stateManager.status) {
            TrackingStatus.ACTIVE -> WorkoutStatus.IN_PROGRESS
            TrackingStatus.PAUSED -> WorkoutStatus.PAUSED
            else -> return
        }
        lastPersistNanos = monotonicClock.elapsedRealtimeNanos()
        attempt {
            flushPoints(current)
            trackingRepository.updateProgress(buildWorkout(current, stateManager.elapsedMs(), status, endTime = null))
        }.onSuccess {
            if (error == TrackingError.PERSISTENCE_FAILED) error = null
        }.onFailure {
            error = TrackingError.PERSISTENCE_FAILED
        }
    }

    private suspend fun flushPoints(current: Session) {
        if (pendingPoints.isEmpty()) return
        trackingRepository.appendPoints(current.workoutId, pendingPoints.toList())
        pendingPoints.clear()
    }

    private fun buildWorkout(current: Session, elapsedMs: Long, status: WorkoutStatus, endTime: Instant?): Workout {
        val metrics = current.metrics
        val movingMs = metrics.movingTimeMs.coerceAtMost(elapsedMs)
        val averageSpeed = PaceCalculator.averageSpeedMps(metrics.distanceM, movingMs)
        return Workout(
            id = current.workoutId,
            activityType = current.activityType,
            startTime = current.startTime,
            endTime = endTime,
            durationMs = elapsedMs,
            movingTimeMs = movingMs,
            distanceM = metrics.distanceM,
            avgPaceSecKm = PaceCalculator.speedToPaceSecPerKm(averageSpeed),
            bestPaceSecKm = PaceCalculator.speedToPaceSecPerKm(metrics.maxSpeedMps.takeIf { it > 0 }),
            avgSpeedMps = averageSpeed ?: 0.0,
            maxSpeedMps = metrics.maxSpeedMps,
            elevationGainM = metrics.elevationGainM,
            caloriesKcal = CalorieEstimator.estimateKcal(current.activityType, current.weightKg, movingMs, averageSpeed),
            status = status,
            notes = null,
            createdAt = current.startTime,
        )
    }

    // ---- State ----

    private fun newAccumulator(activityType: ActivityType, profile: UserProfile) = WorkoutMetricsAccumulator(
        activityType = activityType,
        splitDistanceM = profile.splitDistanceM.takeIf { it > 0 } ?: UserProfile.DEFAULT_SPLIT_DISTANCE_M,
        paceWindowMs = config.paceWindowMs,
        routeMaxPoints = config.routePreviewMaxPoints,
    )

    private fun currentMetrics(): LiveMetrics =
        session?.metrics?.snapshot(stateManager.elapsedMs(), stateManager.status == TrackingStatus.ACTIVE) ?: LiveMetrics()

    private fun publish() {
        val current = session
        _state.value = TrackingState(
            status = stateManager.status,
            workoutId = current?.workoutId,
            activityType = current?.activityType,
            startedAt = current?.startTime,
            metrics = currentMetrics(),
            gps = gps,
            route = current?.metrics?.routePreview ?: emptyList(),
            isRecovered = isRecovered,
            isReceivingLocation = locationJob?.isActive == true,
            error = error,
            completedWorkoutId = completedWorkoutId,
        )
    }

    /** Like runCatching, but never swallows coroutine cancellation. */
    private inline fun <T> attempt(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
