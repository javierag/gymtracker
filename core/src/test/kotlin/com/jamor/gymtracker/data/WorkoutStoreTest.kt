package com.jamor.gymtracker.data

import com.jamor.gymtracker.domain.startWorkout
import com.jamor.gymtracker.model.Exercise
import com.jamor.gymtracker.model.ExerciseKind
import com.jamor.gymtracker.model.ExerciseSet
import com.jamor.gymtracker.model.Workout
import com.jamor.gymtracker.model.WorkoutLog
import kotlin.time.Instant
import java.nio.file.Files
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorkoutStoreTest {
    @Test
    fun missingFileLoadsAnEmptyLog() {
        val directory = Files.createTempDirectory("gymtracker").toFile()
        val store = WorkoutStore(directory.resolve("workouts.yaml"))
        assertEquals(WorkoutLog(), store.load())
    }

    @Test
    fun yamlRoundTripsAndOmitsAbsentFields() {
        val log = WorkoutLog(
            workouts = listOf(
                Workout(
                    id = "w1",
                    place = "Town: \"Gym\"",
                    startedAt = Instant.parse("2026-12-19T18:04:00Z"),
                    exercises = listOf(
                        Exercise(
                            id = "e1",
                            name = "Bench Press",
                            kind = ExerciseKind.Strength,
                            sets = listOf(
                                ExerciseSet.Strength(50.0, 3),
                                ExerciseSet.Strength(45.5, 6),
                            ),
                        ),
                        Exercise(
                            id = "e2",
                            name = "Row",
                            kind = ExerciseKind.Aerobic,
                            sets = listOf(ExerciseSet.Aerobic(level = 5, seconds = null, meters = 2000)),
                        ),
                    ),
                ),
            ),
        )
        val codec = WorkoutCodec()
        val yaml = codec.encode(log)
        assertTrue(yaml.contains("weight: 50\n"))
        assertFalse(yaml.contains("endedAt"))
        assertFalse(yaml.contains("seconds"))
        assertFalse(yaml.contains("tags:"))
        assertEquals(log, codec.decode(yaml))

        val directory = Files.createTempDirectory("gymtracker").toFile()
        val file = directory.resolve("workouts.yaml")
        val store = WorkoutStore(file, codec)
        store.save(log)
        assertEquals(log, store.load())
        assertFalse(directory.resolve("workouts.yaml.tmp").exists())
        assertEquals(yaml, store.readBytes().decodeToString())
    }

    @Test
    fun tagsRoundTripAndOldFilesWithoutTagsStillDecode() {
        val codec = WorkoutCodec()
        val log = WorkoutLog(
            workouts = listOf(
                Workout(
                    id = "w1",
                    place = "Gym",
                    startedAt = Instant.parse("2026-12-19T18:04:00Z"),
                    tags = listOf("legs", "fatigued"),
                ),
            ),
        )
        val yaml = codec.encode(log)
        assertTrue(yaml.contains("tags:\n"))
        assertTrue(yaml.contains("\"legs\""))
        assertTrue(yaml.contains("\"fatigued\""))
        assertEquals(log, codec.decode(yaml))

        val old = """
            version: 1
            workouts:
              - id: "w1"
                place: "Gym"
                startedAt: "2026-12-19T18:04:00Z"
                exercises: []
        """.trimIndent() + "\n"
        val decoded = codec.decode(old)
        assertEquals(emptyList(), decoded.workouts.single().tags)
        assertEquals("Gym", decoded.workouts.single().place)
    }

    @Test
    fun updateReplacesTheFile() {
        val directory = Files.createTempDirectory("gymtracker").toFile()
        val store = WorkoutStore(directory.resolve("workouts.yaml"))
        val updated = store.update { it.startWorkout("w", "Gym", Instant.parse("2026-12-19T18:04:00Z")) }
        assertEquals(updated, store.load())
    }

    @Test
    fun zipContainsTheYamlEntry() {
        val yaml = "version: 1\nworkouts: []\n".toByteArray()
        val zipped = ZipExport.zipWorkouts(yaml)
        ZipInputStream(zipped.inputStream()).use { zip ->
            val entry = zip.nextEntry
            assertEquals(ZipExport.ENTRY_NAME, entry?.name)
            assertEquals(yaml.toList(), zip.readBytes().toList())
            assertEquals(null, zip.nextEntry)
        }
    }
}
