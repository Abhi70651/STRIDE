package com.stride.fitness.core.database.converter

import androidx.room.TypeConverter
import java.time.Instant

/** Stores [Instant] as epoch milliseconds (UTC), which sorts and range-queries correctly in SQLite. */
class Converters {
    @TypeConverter
    fun instantToEpochMillis(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun epochMillisToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)
}
