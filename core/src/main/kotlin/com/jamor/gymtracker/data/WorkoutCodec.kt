package com.jamor.gymtracker.data

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import com.jamor.gymtracker.format.formatNumber
import com.jamor.gymtracker.model.Exercise
import com.jamor.gymtracker.model.ExerciseKind
import com.jamor.gymtracker.model.ExerciseSet
import com.jamor.gymtracker.model.Workout
import com.jamor.gymtracker.model.WorkoutLog
import kotlin.time.Instant
import kotlinx.serialization.Serializable

class WorkoutFileException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class WorkoutCodec {
    private val yaml = Yaml(configuration = YamlConfiguration(strictMode = true))

    fun encode(log: WorkoutLog): String = buildString {
        line("version: ${log.version}")
        if (log.workouts.isEmpty()) {
            line("workouts: []")
            return@buildString
        }
        line("workouts:")
        for (workout in log.workouts) {
            line("  - id: ${yamlString(workout.id)}")
            line("    place: ${yamlString(workout.place)}")
            line("    startedAt: ${yamlString(workout.startedAt.toString())}")
            if (workout.endedAt != null) {
                line("    endedAt: ${yamlString(workout.endedAt.toString())}")
            }
            if (workout.tags.isNotEmpty()) {
                line("    tags:")
                for (tag in workout.tags) {
                    line("      - ${yamlString(tag)}")
                }
            }
            if (workout.exercises.isEmpty()) {
                line("    exercises: []")
                continue
            }
            line("    exercises:")
            for (exercise in workout.exercises) {
                line("      - id: ${yamlString(exercise.id)}")
                line("        name: ${yamlString(exercise.name)}")
                line("        kind: ${exercise.kind.name.lowercase()}")
                if (exercise.sets.isEmpty()) {
                    line("        sets: []")
                    continue
                }
                line("        sets:")
                for (set in exercise.sets) {
                    when (set) {
                        is ExerciseSet.Strength -> {
                            line("          - weight: ${formatNumber(set.weight)}")
                            line("            reps: ${set.reps}")
                        }
                        is ExerciseSet.Aerobic -> {
                            line("          - level: ${set.level}")
                            if (set.seconds != null) line("            seconds: ${set.seconds}")
                            if (set.meters != null) line("            meters: ${set.meters}")
                        }
                    }
                }
            }
        }
    }

    fun decode(text: String): WorkoutLog = try {
        yaml.decodeFromString(FileLog.serializer(), text).toDomain()
    } catch (error: WorkoutFileException) {
        throw error
    } catch (error: Exception) {
        throw WorkoutFileException("Could not read workouts.yaml", error)
    }
}

private fun StringBuilder.line(text: String) {
    append(text)
    append('\n')
}

internal fun yamlString(value: String): String {
    val escaped = buildString {
        for (char in value) {
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(char)
            }
        }
    }
    return "\"$escaped\""
}

@Serializable
private data class FileLog(
    val version: Int = 1,
    val workouts: List<FileWorkout> = emptyList(),
)

@Serializable
private data class FileWorkout(
    val id: String,
    val place: String,
    val startedAt: String,
    val endedAt: String? = null,
    val tags: List<String> = emptyList(),
    val exercises: List<FileExercise> = emptyList(),
)

@Serializable
private data class FileExercise(
    val id: String,
    val name: String,
    val kind: String,
    val sets: List<FileSet> = emptyList(),
)

@Serializable
private data class FileSet(
    val weight: Double? = null,
    val reps: Int? = null,
    val level: Int? = null,
    val seconds: Int? = null,
    val meters: Int? = null,
)

private fun FileLog.toDomain(): WorkoutLog =
    WorkoutLog(version = version, workouts = workouts.map { it.toDomain() })

private fun FileWorkout.toDomain(): Workout = Workout(
    id = id,
    place = place,
    startedAt = startedAt.toInstant(),
    endedAt = endedAt?.toInstant(),
    tags = tags,
    exercises = exercises.map { it.toDomain() },
)

private fun FileExercise.toDomain(): Exercise {
    val parsedKind = when (kind) {
        "strength" -> ExerciseKind.Strength
        "aerobic" -> ExerciseKind.Aerobic
        else -> throw WorkoutFileException("Unknown exercise kind '$kind' on '$name'")
    }
    return Exercise(
        id = id,
        name = name,
        kind = parsedKind,
        sets = sets.map { it.toDomain(parsedKind, name) },
    )
}

private fun FileSet.toDomain(kind: ExerciseKind, exerciseName: String): ExerciseSet = when (kind) {
    ExerciseKind.Strength -> ExerciseSet.Strength(
        weight = weight ?: throw WorkoutFileException("Missing weight on $exerciseName"),
        reps = reps ?: throw WorkoutFileException("Missing reps on $exerciseName"),
    )
    ExerciseKind.Aerobic -> ExerciseSet.Aerobic(
        level = level ?: throw WorkoutFileException("Missing level on $exerciseName"),
        seconds = seconds,
        meters = meters,
    )
}

private fun String.toInstant(): Instant = try {
    Instant.parse(this)
} catch (error: IllegalArgumentException) {
    throw WorkoutFileException("Bad timestamp '$this'", error)
}
