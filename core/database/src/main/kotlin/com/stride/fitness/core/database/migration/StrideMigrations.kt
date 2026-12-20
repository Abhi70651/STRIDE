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
 * History:
 * - 1 -> 2: additive columns on location_points; declared as an `@AutoMigration` on
 *   [com.stride.fitness.core.database.StrideDatabase] (verified against schemas/1.json at build time).
 *
 * Hand-written migrations for non-additive changes go in [ALL].
 */
object StrideMigrations {
    val ALL: Array<Migration> = emptyArray()
}
