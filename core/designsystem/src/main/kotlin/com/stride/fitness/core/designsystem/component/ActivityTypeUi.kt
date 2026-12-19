package com.stride.fitness.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.stride.fitness.core.designsystem.R
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.domain.model.ActivityType

@get:DrawableRes
val ActivityType.iconRes: Int
    get() = when (this) {
        ActivityType.RUNNING -> StrideIcons.Running
        ActivityType.WALKING -> StrideIcons.Walking
        ActivityType.CYCLING -> StrideIcons.Cycling
        ActivityType.HIKING -> StrideIcons.Hiking
    }

@get:StringRes
val ActivityType.labelRes: Int
    get() = when (this) {
        ActivityType.RUNNING -> R.string.activity_running
        ActivityType.WALKING -> R.string.activity_walking
        ActivityType.CYCLING -> R.string.activity_cycling
        ActivityType.HIKING -> R.string.activity_hiking
    }
