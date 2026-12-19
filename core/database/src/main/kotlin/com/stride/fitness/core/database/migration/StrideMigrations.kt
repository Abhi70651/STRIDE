package com.stride.fitness.core.database.migration

import androidx.room.migration.Migration

/**
 * Registry of schema migrations. Workout history is irreplaceable user data, so the database is
 * built WITHOUT `fallbackToDestructiveMigration()`: a missing migration makes Room fail loudly
 * instead of silently wiping workouts.
 *
 * Adding a schema change:
 * 1. Bump [com.stride.fitness.core.database.StrideDatabase.VERSION].
 * 2. Add a `Migration(n, n + 1)` here (or an `@AutoMigration` for purely additive changes).
 * 3. Build once; Room exports `schemas/<n+1>.json`. Commit it.
 * 4. Add a `MigrationTestHelper` test in androidTest that migrates n -> n + 1.
 *
 * Version 1 is the initial schema, so no migrations exist yet.
 */
object StrideMigrations {
    val ALL: Array<Migration> = emptyArray()
}
