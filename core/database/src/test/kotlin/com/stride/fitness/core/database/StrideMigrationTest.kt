package com.stride.fitness.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Verifies that upgrading an existing install keeps every workout and GPS point.
 * Runs on the JVM with Robolectric's real SQLite.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34]) // API 35+ sandboxes need Java 21; this machine builds with JDK 17
class StrideMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), StrideDatabase::class.java)

    /** Absolute path: the helper's driver compares the requested file with the configured name. */
    private val dbPath: String
        get() = ApplicationProvider.getApplicationContext<android.content.Context>().getDatabasePath(DB).absolutePath

    @Test
    fun `version 1 data survives the migration to version 2`() {
        helper.createDatabase(dbPath, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO workouts (id, activityType, startTime, endTime, durationMs, movingTimeMs, distanceM,
                    avgPaceSecKm, bestPaceSecKm, avgSpeedMps, maxSpeedMps, elevationGainM, caloriesKcal, status, notes, createdAt)
                VALUES (7, 'RUNNING', 1764572400000, 1764573900000, 1500000, 1480000, 5000.0,
                    300.0, 280.0, 3.3, 4.1, 12.0, NULL, 'COMPLETED', NULL, 1764572400000)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO location_points (workoutId, latitude, longitude, altitudeM, accuracyM, speedMps, bearingDeg, timestamp, isAccepted)
                VALUES (7, 52.0, 4.0, 3.0, 5.0, 3.0, 90.0, 1764572401000, 1)
                """.trimIndent(),
            )
        }

        // Validates the migrated schema against the exported 2.json.
        helper.runMigrationsAndValidate(dbPath, 2, true).use { db ->
            db.query("SELECT segment, activeElapsedMs, rejectReason FROM location_points WHERE workoutId = 7").use { c ->
                c.moveToFirst()
                assertEquals(0, c.getInt(0))
                assertEquals(true, c.isNull(1))
                assertEquals(true, c.isNull(2))
            }
            db.query("SELECT distanceM FROM workouts WHERE id = 7").use { c ->
                c.moveToFirst()
                assertEquals(5000.0, c.getDouble(0), 0.0)
            }
        }

        // And Room itself opens the migrated file with its declared migrations.
        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), StrideDatabase::class.java, dbPath)
            .allowMainThreadQueries()
            .build()
        try {
            val count = room.openHelper.readableDatabase.query("SELECT COUNT(*) FROM workouts").use { it.moveToFirst(); it.getInt(0) }
            assertEquals(1, count)
        } finally {
            room.close()
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
