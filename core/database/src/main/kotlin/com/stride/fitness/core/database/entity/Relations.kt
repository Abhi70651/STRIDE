package com.stride.fitness.core.database.entity

import androidx.room.Embedded
import androidx.room.Relation

data class WorkoutWithSplits(
    @Embedded val workout: WorkoutEntity,
    @Relation(parentColumn = "id", entityColumn = "workoutId")
    val splits: List<SplitEntity>,
)
