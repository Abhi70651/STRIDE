package com.stride.fitness.feature.tracking.di

import com.stride.fitness.core.tracking.LocationProvider
import com.stride.fitness.core.tracking.MonotonicClock
import com.stride.fitness.core.tracking.TrackingConfig
import com.stride.fitness.core.tracking.TrackingController
import com.stride.fitness.core.tracking.coach.AudioCoach
import com.stride.fitness.core.tracking.coach.SilentAudioCoach
import com.stride.fitness.feature.tracking.location.AndroidMonotonicClock
import com.stride.fitness.feature.tracking.location.LocationManagerProvider
import com.stride.fitness.feature.tracking.service.TrackingServiceController
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TrackingBindingsModule {
    @Binds abstract fun locationProvider(impl: LocationManagerProvider): LocationProvider

    @Binds abstract fun monotonicClock(impl: AndroidMonotonicClock): MonotonicClock

    @Binds abstract fun trackingController(impl: TrackingServiceController): TrackingController

    /** Voice coaching arrives in the next phase; the engine already calls the coach hooks. */
    @Binds abstract fun audioCoach(impl: SilentAudioCoach): AudioCoach
}

@Module
@InstallIn(SingletonComponent::class)
internal object TrackingConfigModule {
    @Provides
    fun trackingConfig(): TrackingConfig = TrackingConfig()
}
