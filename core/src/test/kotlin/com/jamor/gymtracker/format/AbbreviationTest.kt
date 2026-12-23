package com.jamor.gymtracker.format

import com.jamor.gymtracker.model.Exercise
import com.jamor.gymtracker.model.ExerciseKind
import com.jamor.gymtracker.model.ExerciseSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AbbreviationTest {
    @Test
    fun strengthGroupsConsecutiveWeights() {
        val exercise = strength(
            ExerciseSet.Strength(50.0, 3),
            ExerciseSet.Strength(45.0, 6),
            ExerciseSet.Strength(45.0, 6),
        )
        assertEquals("50#3 & 45#6,6", format(exercise))
        assertRoundTrip(exercise)
    }

    @Test
    fun strengthKeepsAReturnToAnEarlierWeightSeparate() {
        val exercise = strength(
            ExerciseSet.Strength(50.0, 3),
            ExerciseSet.Strength(45.0, 6),
            ExerciseSet.Strength(50.0, 3),
        )
        assertEquals("50#3 & 45#6 & 50#3", format(exercise))
        assertRoundTrip(exercise)
    }

    @Test
    fun strengthKeepsADecimalWeight() {
        val exercise = strength(ExerciseSet.Strength(52.5, 8))
        assertEquals("52.5#8", format(exercise))
        assertRoundTrip(exercise)
    }

    @Test
    fun aerobicTimeThenDistance() {
        val single = aerobic(ExerciseSet.Aerobic(5, 600, 2000))
        assertEquals("l5#10m:2km", format(single))
        assertRoundTrip(single)

        val twoSets = aerobic(
            ExerciseSet.Aerobic(19, 11 * 60, 10),
            ExerciseSet.Aerobic(19, 40 * 60, 39),
        )
        assertEquals("l19#11m:10m,40m:39m", format(twoSets))
        assertRoundTrip(twoSets)
    }

    @Test
    fun aerobicOmitsTimeOrDistance() {
        val distanceOnly = aerobic(ExerciseSet.Aerobic(5, null, 2000))
        assertEquals("l5#0:2km", format(distanceOnly))
        assertRoundTrip(distanceOnly)

        val recordedZero = aerobic(ExerciseSet.Aerobic(5, 0, null))
        assertEquals("l5#0m", format(recordedZero))
        assertRoundTrip(recordedZero)
        assertEquals(recordedZero.sets, parse("l5#0s", ExerciseKind.Aerobic))
    }

    @Test
    fun aerobicLevelChangeUsesAmpersand() {
        val changed = aerobic(
            ExerciseSet.Aerobic(5, 600, null),
            ExerciseSet.Aerobic(5, 600, null),
            ExerciseSet.Aerobic(8, 300, 1000),
        )
        assertEquals("l5#10m,10m & l8#5m:1km", format(changed))
        assertRoundTrip(changed)

        val returned = aerobic(
            ExerciseSet.Aerobic(5, 600, null),
            ExerciseSet.Aerobic(6, 12 * 60, null),
            ExerciseSet.Aerobic(5, 8 * 60, null),
        )
        assertEquals("l5#10m & l6#12m & l5#8m", format(returned))
        assertRoundTrip(returned)
    }

    @Test
    fun oneDecimalKilometerRoundTrips() {
        val exercise = aerobic(ExerciseSet.Aerobic(4, 90, 1500))
        assertEquals("l4#1.5m:1.5km", format(exercise))
        assertRoundTrip(exercise)
        assertEquals(exercise.sets, parse("l4#90s:1.5km", ExerciseKind.Aerobic))
    }

    @Test
    fun fractionalMinutesRoundTrip() {
        val exercise = aerobic(ExerciseSet.Aerobic(5, 210, null))
        assertEquals("l5#3.5m", format(exercise))
        assertRoundTrip(exercise)
        assertEquals("Level 5, 3.5 min", describe(exercise.sets.single()))
        assertFailsWith<NotationException> { parse("l5#3.01m", ExerciseKind.Aerobic) }
    }

    @Test
    fun emptyExerciseIsBlank() {
        assertEquals("", format(strength()))
        assertEquals(emptyList(), parse("", ExerciseKind.Strength))
    }

    @Test
    fun garbageIsRejected() {
        assertFailsWith<NotationException> { parse("50", ExerciseKind.Strength) }
        assertFailsWith<NotationException> { parse("l5:10m", ExerciseKind.Aerobic) }
    }

    @Test
    fun plainLanguageSetLines() {
        assertEquals("50 kg × 3 reps", describe(ExerciseSet.Strength(50.0, 3)))
        assertEquals("1 kg × 1 rep", describe(ExerciseSet.Strength(1.0, 1)))
        assertEquals("Level 5, 10 min, 2 km", describe(ExerciseSet.Aerobic(5, 600, 2000)))
        assertEquals("Level 5, 2 km", describe(ExerciseSet.Aerobic(5, null, 2000)))
    }

    private fun assertRoundTrip(exercise: Exercise) {
        val text = format(exercise)
        val parsed = parse(text, exercise.kind)
        assertEquals(exercise.sets, parsed)
        assertEquals(text, format(exercise.copy(sets = parsed)))
    }

    private fun strength(vararg sets: ExerciseSet.Strength) = Exercise(
        id = "e",
        name = "Bench Press",
        kind = ExerciseKind.Strength,
        sets = sets.toList(),
    )

    private fun aerobic(vararg sets: ExerciseSet.Aerobic) = Exercise(
        id = "e",
        name = "Row",
        kind = ExerciseKind.Aerobic,
        sets = sets.toList(),
    )
}
