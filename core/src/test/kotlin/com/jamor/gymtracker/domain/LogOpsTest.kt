package com.jamor.gymtracker.domain

import com.jamor.gymtracker.model.Exercise
import com.jamor.gymtracker.model.ExerciseKind
import com.jamor.gymtracker.model.ExerciseSet
import com.jamor.gymtracker.model.Workout
import com.jamor.gymtracker.model.WorkoutLog
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LogOpsTest {
    private val earlier = Instant.parse("2026-12-18T15:00:00Z")
    private val later = Instant.parse("2026-12-19T18:00:00Z")
    private val zone = TimeZone.UTC

    @Test
    fun placesAndExercisesOrderByFrequencyThenRecency() {
        val log = WorkoutLog(
            workouts = listOf(
                workout("a", "Downtown", earlier, exercise("e1", "Bench press", ExerciseKind.Strength), ended = earlier),
                workout("b", "downtown", later, exercise("e2", "Bench Press", ExerciseKind.Strength)),
                workout("c", "Hotel", later, exercise("e3", "Row", ExerciseKind.Aerobic)),
            ),
        )

        assertEquals(listOf("downtown", "Hotel"), log.placesByFrequency().map { it.name })
        val catalog = log.exerciseCatalog()
        assertEquals("Bench Press", catalog.first().name)
        assertEquals(ExerciseKind.Strength, catalog.first().kind)
        assertEquals(2, catalog.first().count)
        assertEquals(ExerciseKind.Aerobic, catalog.first { it.name == "Row" }.kind)
    }

    @Test
    fun latestPerformanceCopiesTheMostRecentSets() {
        val olderSets = listOf(ExerciseSet.Strength(40.0, 8))
        val newerSets = listOf(ExerciseSet.Strength(50.0, 5), ExerciseSet.Strength(50.0, 5))
        val log = WorkoutLog(
            workouts = listOf(
                workout("a", "Gym", earlier, exercise("e1", "Squat", ExerciseKind.Strength, olderSets), ended = earlier),
                workout("b", "Gym", later, exercise("e2", "squat", ExerciseKind.Strength, newerSets)),
            ),
        )
        assertEquals(newerSets, log.latestPerformance("Squat")?.sets)
    }

    @Test
    fun searchMatchesPlaceOrExerciseAndSortsNewestFirst() {
        val log = WorkoutLog(
            workouts = listOf(
                workout("a", "Downtown", earlier, exercise("e1", "Bench Press", ExerciseKind.Strength), ended = earlier),
                workout("b", "Hotel", later, exercise("e2", "Row", ExerciseKind.Aerobic)),
            ),
        )
        assertEquals(listOf("b", "a"), log.search("").map { it.id })
        assertEquals(listOf("a"), log.search("bench").map { it.id })
        assertEquals(listOf("b"), log.search("HOTEL").map { it.id })
    }

    @Test
    fun sameLocalDayUsesTheGivenZone() {
        val workout = workout("a", "Gym", Instant.parse("2026-12-19T02:30:00Z"))
        assertTrue(workout.startsOn(LocalDate(2026, 12, 19), zone))
        assertTrue(!workout.startsOn(LocalDate(2026, 12, 18), zone))
    }

    @Test
    fun startEndAndResumeKeepTheExercises() {
        val started = WorkoutLog().startWorkout("w", " Gym ", earlier)
        assertEquals("Gym", started.workout("w")?.place)
        assertNull(started.workout("w")?.endedAt)
        val withSet = started.addExercise(
            "w",
            exercise("e", "Bench", ExerciseKind.Strength, listOf(ExerciseSet.Strength(50.0, 5))),
        )
        val ended = withSet.endWorkout("w", later)
        assertEquals(later, ended.workout("w")?.endedAt)
        assertEquals(1, ended.workout("w")?.exercises?.size)
        val resumed = ended.resumeWorkout("w")
        assertNull(resumed.workout("w")?.endedAt)
        assertEquals("w", resumed.inProgress()?.id)
    }

    @Test
    fun otherOpenWorkoutBlocksASecondResumeTarget() {
        val log = WorkoutLog(
            workouts = listOf(
                workout("open", "Gym", later),
                workout("done", "Gym", earlier, ended = earlier),
            ),
        )
        assertEquals("open", log.inProgress()?.id)
        assertEquals("open", log.otherInProgress("done")?.id)
        assertNull(log.otherInProgress("open"))
    }

    @Test
    fun joinExercisesRewritesCheckedNamesIncludingAnOpenWorkout() {
        val log = WorkoutLog(
            workouts = listOf(
                workout(
                    "open",
                    "Gym",
                    later,
                    exercise("e1", "Benchh", ExerciseKind.Strength, listOf(ExerciseSet.Strength(50.0, 5))),
                ),
                workout("old", "Gym", earlier, exercise("e2", "Bench Press", ExerciseKind.Strength), ended = earlier),
                workout("other", "Gym", earlier, exercise("e3", "Row", ExerciseKind.Aerobic), ended = earlier),
            ),
        )
        val joined = log.joinExercises(setOf("Benchh", "Bench Press"), "Bench Press")
        val updated = assertIs<JoinOutcome.Updated>(joined)
        assertEquals(1, updated.entries)
        assertEquals(1, updated.workouts)
        val names = updated.log.workouts.flatMap { workout -> workout.exercises.map { it.name } }
        assertEquals(listOf("Bench Press", "Bench Press", "Row"), names)
        assertEquals(listOf(ExerciseSet.Strength(50.0, 5)), updated.log.workout("open")?.exercises?.single()?.sets)
        assertNull(updated.log.workout("open")?.endedAt)
    }

    @Test
    fun joinOneExerciseIsARename() {
        val log = WorkoutLog(
            workouts = listOf(workout("a", "Gym", earlier, exercise("e", "Squatt", ExerciseKind.Strength))),
        )
        val renamed = assertIs<JoinOutcome.Updated>(log.joinExercises(setOf("Squatt"), "Squat"))
        assertEquals("Squat", renamed.log.workouts.single().exercises.single().name)
    }

    @Test
    fun joinLeavesUnselectedNamesAlone() {
        val log = WorkoutLog(
            workouts = listOf(
                workout("a", "Gym", earlier, exercise("e1", "Bench", ExerciseKind.Strength), ended = earlier),
                workout("b", "Gym", later, exercise("e2", "Squat", ExerciseKind.Strength)),
            ),
        )
        val updated = assertIs<JoinOutcome.Updated>(log.joinExercises(setOf("Bench"), "Bench Press"))
        assertEquals("Squat", updated.log.workout("b")?.exercises?.single()?.name)
    }

    @Test
    fun joinRefusesMixedKindsAndANameUsedByTheOtherKind() {
        val mixed = WorkoutLog(
            workouts = listOf(
                workout("a", "Gym", earlier, exercise("e1", "Row", ExerciseKind.Aerobic), ended = earlier),
                workout("b", "Gym", later, exercise("e2", "Rower", ExerciseKind.Strength)),
            ),
        )
        assertIs<JoinOutcome.Rejected.MixedKinds>(mixed.joinExercises(setOf("Row", "Rower"), "Row"))

        val clash = WorkoutLog(
            workouts = listOf(
                workout("a", "Gym", earlier, exercise("e1", "Row", ExerciseKind.Aerobic), ended = earlier),
                workout("b", "Gym", later, exercise("e2", "Rower", ExerciseKind.Strength)),
            ),
        )
        assertIs<JoinOutcome.Rejected.OtherKindUsesName>(clash.joinExercises(setOf("Rower"), "Row"))
    }

    @Test
    fun joinPlacesRewritesEveryMatchingWorkout() {
        val log = WorkoutLog(
            workouts = listOf(
                workout("a", "Down Town", earlier, ended = earlier),
                workout("b", "Downtown", later),
                workout("c", "Hotel", later, ended = later),
            ),
        )
        val updated = assertIs<JoinOutcome.Updated>(log.joinPlaces(setOf("Down Town", "Downtown"), "Downtown Gym"))
        assertEquals(listOf("Downtown Gym", "Downtown Gym", "Hotel"), updated.log.workouts.map { it.place })
        assertEquals(2, updated.workouts)
    }

    @Test
    fun recentTagsUseTheNewestSpellingAndStartCopiesNormalizedTags() {
        val log = WorkoutLog(
            workouts = listOf(
                workout("old", "Gym", earlier, ended = earlier, tags = listOf("Legs", "sore")),
                workout("newer", "Gym", later, tags = listOf("legs", "fatigued")),
                workout("same-time", "Gym", later, tags = listOf("Hotel")),
            ),
        )
        assertEquals(listOf("Hotel", "legs", "fatigued", "sore"), log.recentTags())

        val started = log.startWorkout("w", "Gym", later, listOf(" Legs ", "legs", "", "fatigued"))
        assertEquals(listOf("Legs", "fatigued"), started.workout("w")?.tags)
    }

    @Test
    fun startFromCopiesPlaceAndTagsButNotExercises() {
        val source = workout(
            "src",
            "Hotel",
            earlier,
            exercise("e", "Squat", ExerciseKind.Strength, listOf(ExerciseSet.Strength(40.0, 8))),
            ended = earlier,
            tags = listOf("legs", "fatigued"),
        )
        val log = WorkoutLog(workouts = listOf(source))
        val copied = log.startFrom("new", "src", later).workout("new")
        assertEquals("Hotel", copied?.place)
        assertEquals(listOf("legs", "fatigued"), copied?.tags)
        assertEquals(emptyList(), copied?.exercises)
        assertNull(copied?.endedAt)
        assertEquals(later, copied?.startedAt)
        assertEquals(source, log.startFrom("missing", "gone", later).workouts.single())
    }

    @Test
    fun searchMatchesTags() {
        val log = WorkoutLog(
            workouts = listOf(
                workout("a", "Downtown", earlier, ended = earlier, tags = listOf("push")),
                workout("b", "Hotel", later, tags = listOf("Legs")),
            ),
        )
        assertEquals(listOf("b"), log.search("legs").map { it.id })
    }

    @Test
    fun joinTagsRewritesCollapsesAndLeavesOtherTags() {
        val log = WorkoutLog(
            workouts = listOf(
                workout("a", "Gym", earlier, ended = earlier, tags = listOf("Legs", "arms")),
                workout("b", "Gym", later, tags = listOf("leg", "LEGS", "fresh")),
                workout("c", "Hotel", later, ended = later, tags = listOf("fatigued")),
            ),
        )
        val updated = assertIs<JoinOutcome.Updated>(log.joinTags(setOf("Legs", "leg", "LEGS"), "legs"))
        assertEquals(listOf("legs", "arms"), updated.log.workout("a")?.tags)
        assertEquals(listOf("legs", "fresh"), updated.log.workout("b")?.tags)
        assertEquals(listOf("fatigued"), updated.log.workout("c")?.tags)
        assertEquals(2, updated.workouts)
        assertEquals(3, updated.entries)
        val collided = WorkoutLog(
            workouts = listOf(workout("d", "Gym", later, tags = listOf("Legs", "arms"))),
        )
        val merged = assertIs<JoinOutcome.Updated>(collided.joinTags(setOf("arms"), "legs"))
        assertEquals(listOf("legs"), merged.log.workout("d")?.tags)
        assertIs<JoinOutcome.Rejected.BlankName>(log.joinTags(setOf("Legs"), " "))
        assertIs<JoinOutcome.Rejected.EmptySelection>(log.joinTags(emptySet(), "legs"))
        assertIs<JoinOutcome.Unchanged>(log.joinTags(setOf("fatigued"), "fatigued"))
    }

    private fun workout(
        id: String,
        place: String,
        started: Instant,
        exercise: Exercise? = null,
        ended: Instant? = null,
        tags: List<String> = emptyList(),
    ) = Workout(
        id = id,
        place = place,
        startedAt = started,
        endedAt = ended,
        tags = tags,
        exercises = listOfNotNull(exercise),
    )

    private fun exercise(
        id: String,
        name: String,
        kind: ExerciseKind,
        sets: List<ExerciseSet> = emptyList(),
    ) = Exercise(id = id, name = name, kind = kind, sets = sets)
}
