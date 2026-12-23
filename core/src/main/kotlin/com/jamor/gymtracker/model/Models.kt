package com.jamor.gymtracker.model

import kotlin.time.Instant

enum class ExerciseKind { Strength, Aerobic }

sealed class ExerciseSet {
    data class Strength(val weight: Double, val reps: Int) : ExerciseSet()

    data class Aerobic(val level: Int, val seconds: Int?, val meters: Int?) : ExerciseSet()
}

data class Exercise(
    val id: String,
    val name: String,
    val kind: ExerciseKind,
    val sets: List<ExerciseSet> = emptyList(),
)

data class Workout(
    val id: String,
    val place: String,
    val startedAt: Instant,
    val endedAt: Instant? = null,
    val tags: List<String> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
)

data class WorkoutLog(
    val version: Int = 1,
    val workouts: List<Workout> = emptyList(),
)
