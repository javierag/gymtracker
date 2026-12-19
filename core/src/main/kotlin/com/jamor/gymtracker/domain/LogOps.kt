package com.jamor.gymtracker.domain

import com.jamor.gymtracker.model.Exercise
import com.jamor.gymtracker.model.ExerciseKind
import com.jamor.gymtracker.model.Workout
import com.jamor.gymtracker.model.WorkoutLog
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class NameCount(val name: String, val count: Int, val lastUsed: Instant)

data class ExerciseStat(
    val name: String,
    val kind: ExerciseKind,
    val count: Int,
    val lastUsed: Instant,
)

data class StoredName(val name: String, val count: Int, val kind: ExerciseKind?)

sealed class JoinOutcome {
    data class Updated(val log: WorkoutLog, val entries: Int, val workouts: Int) : JoinOutcome()

    data class Unchanged(val log: WorkoutLog) : JoinOutcome()

    sealed class Rejected : JoinOutcome() {
        data object BlankName : Rejected()

        data object EmptySelection : Rejected()

        data object MixedKinds : Rejected()

        data object OtherKindUsesName : Rejected()
    }
}

fun WorkoutLog.workout(id: String): Workout? = workouts.find { it.id == id }

fun WorkoutLog.inProgress(): Workout? = openWorkouts().maxWithOrNull(openOrder())?.value

fun WorkoutLog.otherInProgress(thanId: String): Workout? =
    openWorkouts().filter { it.value.id != thanId }.maxWithOrNull(openOrder())?.value

fun Workout.startsOn(day: LocalDate, zone: TimeZone): Boolean =
    startedAt.toLocalDateTime(zone).date == day

fun WorkoutLog.placesByFrequency(): List<NameCount> {
    data class Hit(val name: String, val at: Instant, val seq: Int)
    val hits = workouts.mapIndexed { index, workout -> Hit(workout.place, workout.startedAt, index) }
    return hits.groupBy { it.name.lowercase() }.map { (_, group) ->
        val latest = group.maxWith(compareBy<Hit> { it.at }.thenBy { it.seq })
        NameCount(latest.name, group.size, latest.at)
    }.sortedWith(compareByDescending<NameCount> { it.count }.thenByDescending { it.lastUsed })
}

fun WorkoutLog.exerciseCatalog(): List<ExerciseStat> {
    data class Hit(val name: String, val kind: ExerciseKind, val at: Instant, val seq: Int)
    var seq = 0
    val hits = workouts.flatMap { workout ->
        workout.exercises.map { exercise -> Hit(exercise.name, exercise.kind, workout.startedAt, seq++) }
    }
    return hits.groupBy { it.name.lowercase() }.map { (_, group) ->
        val latest = group.maxWith(compareBy<Hit> { it.at }.thenBy { it.seq })
        ExerciseStat(latest.name, latest.kind, group.size, latest.at)
    }.sortedWith(compareByDescending<ExerciseStat> { it.count }.thenByDescending { it.lastUsed })
}

fun WorkoutLog.latestPerformance(name: String): Exercise? {
    data class Hit(val exercise: Exercise, val at: Instant, val seq: Int)
    var seq = 0
    val hits = workouts.flatMap { workout ->
        workout.exercises.map { exercise -> Hit(exercise, workout.startedAt, seq++) }
    }
    return hits
        .filter { it.exercise.name.equals(name, ignoreCase = true) }
        .maxWithOrNull(compareBy<Hit> { it.at }.thenBy { it.seq })
        ?.exercise
}

fun WorkoutLog.storedExerciseNames(): List<StoredName> =
    workouts.flatMap { it.exercises }
        .groupBy { it.name }
        .map { (name, exercises) ->
            StoredName(name, exercises.size, exercises.map { it.kind }.toSet().singleOrNull())
        }
        .sortedWith(compareByDescending<StoredName> { it.count }.thenBy { it.name.lowercase() })

fun WorkoutLog.storedPlaceNames(): List<StoredName> =
    workouts.groupBy { it.place }
        .map { (name, items) -> StoredName(name, items.size, null) }
        .sortedWith(compareByDescending<StoredName> { it.count }.thenBy { it.name.lowercase() })

fun WorkoutLog.search(query: String): List<Workout> {
    val trimmed = query.trim()
    val filtered = if (trimmed.isEmpty()) {
        workouts
    } else {
        workouts.filter { workout ->
            workout.place.contains(trimmed, ignoreCase = true) ||
                workout.exercises.any { it.name.contains(trimmed, ignoreCase = true) }
        }
    }
    return filtered.withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<Workout>> { it.value.startedAt }.thenByDescending { it.index },
        )
        .map { it.value }
}

fun WorkoutLog.startWorkout(id: String, place: String, at: Instant): WorkoutLog {
    val trimmed = place.trim()
    require(trimmed.isNotEmpty()) { "Place is required" }
    return copy(workouts = workouts + Workout(id = id, place = trimmed, startedAt = at))
}

fun WorkoutLog.endWorkout(id: String, at: Instant): WorkoutLog =
    updateWorkout(id) { it.copy(endedAt = at) }

fun WorkoutLog.resumeWorkout(id: String): WorkoutLog =
    updateWorkout(id) { it.copy(endedAt = null) }

fun WorkoutLog.removeWorkout(id: String): WorkoutLog =
    copy(workouts = workouts.filter { it.id != id })

fun WorkoutLog.addExercise(workoutId: String, exercise: Exercise): WorkoutLog =
    updateWorkout(workoutId) { it.copy(exercises = it.exercises + exercise) }

fun WorkoutLog.replaceExercise(workoutId: String, exercise: Exercise): WorkoutLog =
    updateWorkout(workoutId) { workout ->
        workout.copy(
            exercises = workout.exercises.map { if (it.id == exercise.id) exercise else it },
        )
    }

fun WorkoutLog.removeExercise(workoutId: String, exerciseId: String): WorkoutLog =
    updateWorkout(workoutId) { workout ->
        workout.copy(exercises = workout.exercises.filter { it.id != exerciseId })
    }

fun WorkoutLog.joinExercises(sources: Set<String>, resultName: String): JoinOutcome {
    val result = resultName.trim()
    if (sources.isEmpty()) return JoinOutcome.Rejected.EmptySelection
    if (result.isEmpty()) return JoinOutcome.Rejected.BlankName
    val affected = workouts.flatMap { it.exercises }.filter { it.name in sources }
    val kinds = affected.map { it.kind }.toSet()
    if (kinds.size > 1) return JoinOutcome.Rejected.MixedKinds
    val kind = kinds.singleOrNull()
    if (kind != null) {
        val clash = workouts.flatMap { it.exercises }.any { exercise ->
            exercise.name !in sources &&
                exercise.name.equals(result, ignoreCase = true) &&
                exercise.kind != kind
        }
        if (clash) return JoinOutcome.Rejected.OtherKindUsesName
    }
    val changing = affected.filter { it.name != result }
    if (changing.isEmpty()) return JoinOutcome.Unchanged(this)
    val workoutCount = workouts.count { workout -> workout.exercises.any { it.name in sources && it.name != result } }
    val updated = copy(
        workouts = workouts.map { workout ->
            workout.copy(
                exercises = workout.exercises.map { exercise ->
                    if (exercise.name in sources) exercise.copy(name = result) else exercise
                },
            )
        },
    )
    return JoinOutcome.Updated(updated, changing.size, workoutCount)
}

fun WorkoutLog.joinPlaces(sources: Set<String>, resultName: String): JoinOutcome {
    val result = resultName.trim()
    if (sources.isEmpty()) return JoinOutcome.Rejected.EmptySelection
    if (result.isEmpty()) return JoinOutcome.Rejected.BlankName
    val changing = workouts.filter { it.place in sources && it.place != result }
    if (changing.isEmpty()) return JoinOutcome.Unchanged(this)
    val updated = copy(
        workouts = workouts.map { workout ->
            if (workout.place in sources) workout.copy(place = result) else workout
        },
    )
    return JoinOutcome.Updated(updated, changing.size, changing.size)
}

private fun WorkoutLog.updateWorkout(id: String, block: (Workout) -> Workout): WorkoutLog {
    if (workouts.none { it.id == id }) return this
    return copy(workouts = workouts.map { if (it.id == id) block(it) else it })
}

private fun WorkoutLog.openWorkouts() = workouts.withIndex().filter { it.value.endedAt == null }

private fun openOrder() = compareBy<IndexedValue<Workout>> { it.value.startedAt }.thenBy { it.index }
