package com.jamor.gymtracker.format

import com.jamor.gymtracker.model.Exercise
import com.jamor.gymtracker.model.ExerciseKind
import com.jamor.gymtracker.model.ExerciseSet
import java.math.BigDecimal

class NotationException(message: String) : IllegalArgumentException(message)

fun format(exercise: Exercise): String = when (exercise.kind) {
    ExerciseKind.Strength -> formatStrength(exercise.sets.filterIsInstance<ExerciseSet.Strength>())
    ExerciseKind.Aerobic -> formatAerobic(exercise.sets.filterIsInstance<ExerciseSet.Aerobic>())
}

fun parse(text: String, kind: ExerciseKind): List<ExerciseSet> {
    val parser = NotationParser(text)
    return when (kind) {
        ExerciseKind.Strength -> parser.parseStrength()
        ExerciseKind.Aerobic -> parser.parseAerobic()
    }
}

fun formatNumber(value: Double): String =
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

fun formatTime(seconds: Int?): String = when {
    seconds == null -> "0"
    seconds == 0 -> "0s"
    seconds % 3600 == 0 -> "${seconds / 3600}h"
    seconds % 60 == 0 -> "${seconds / 60}m"
    else -> "${seconds}s"
}

fun formatDistance(meters: Int): String {
    if (meters >= 1000 && meters % 100 == 0) {
        val tenths = meters / 100
        val whole = tenths / 10
        val fraction = tenths % 10
        return if (fraction == 0) "${whole}km" else "$whole.${fraction}km"
    }
    return "${meters}m"
}

private fun formatStrength(sets: List<ExerciseSet.Strength>): String {
    if (sets.isEmpty()) return ""
    val groups = mutableListOf<Pair<String, MutableList<Int>>>()
    for (set in sets) {
        val key = formatNumber(set.weight)
        val last = groups.lastOrNull()
        if (last != null && last.first == key) {
            last.second += set.reps
        } else {
            groups += key to mutableListOf(set.reps)
        }
    }
    return groups.joinToString(" & ") { (weight, reps) ->
        "$weight#${reps.joinToString(",")}"
    }
}

private fun formatAerobic(sets: List<ExerciseSet.Aerobic>): String {
    if (sets.isEmpty()) return ""
    val groups = mutableListOf<Pair<Int, MutableList<ExerciseSet.Aerobic>>>()
    for (set in sets) {
        val last = groups.lastOrNull()
        if (last != null && last.first == set.level) {
            last.second += set
        } else {
            groups += set.level to mutableListOf(set)
        }
    }
    return groups.joinToString(" & ") { (level, group) ->
        "l$level#${group.joinToString(",") { effort(it) }}"
    }
}

private fun effort(set: ExerciseSet.Aerobic): String {
    val time = formatTime(set.seconds)
    val meters = set.meters ?: return time
    return "$time:${formatDistance(meters)}"
}

private class NotationParser(private val text: String) {
    private var index = 0

    fun parseStrength(): List<ExerciseSet.Strength> {
        if (text.isEmpty()) return emptyList()
        val sets = mutableListOf<ExerciseSet.Strength>()
        while (true) {
            val weight = decimal()
            expect('#')
            val reps = mutableListOf(integer())
            while (peek(',')) {
                index++
                reps += integer()
            }
            reps.forEach { sets += ExerciseSet.Strength(weight, it) }
            if (!separator()) break
        }
        end()
        return sets
    }

    fun parseAerobic(): List<ExerciseSet.Aerobic> {
        if (text.isEmpty()) return emptyList()
        val sets = mutableListOf<ExerciseSet.Aerobic>()
        while (true) {
            expect('l')
            val level = integer()
            expect('#')
            do {
                sets += effort(level)
            } while (consume(','))
            if (!separator()) break
        }
        end()
        return sets
    }

    private fun effort(level: Int): ExerciseSet.Aerobic {
        val seconds = time()
        val meters = if (consume(':')) distance() else null
        return ExerciseSet.Aerobic(level, seconds, meters)
    }

    private fun time(): Int? {
        val token = rawNumber()
        val unit = when {
            peek('h') || peek('m') || peek('s') -> text[index].also { index++ }
            else -> null
        }
        if (unit == null) {
            if (token == "0") return null
            fail("time unit")
        }
        if ('.' in token) fail("fractional time")
        val value = token.toInt()
        return when (unit) {
            'h' -> value * 3600
            'm' -> value * 60
            's' -> value
            else -> fail("time unit")
        }
    }

    private fun distance(): Int {
        val token = rawNumber()
        val meters = if (text.startsWith("km", index)) {
            index += 2
            val scaled = BigDecimal(token).multiply(BigDecimal(1000))
            if (scaled.stripTrailingZeros().scale() > 0) fail("distance")
            scaled.intValueExact()
        } else if (consume('m')) {
            if ('.' in token) fail("distance")
            token.toInt()
        } else {
            fail("distance unit")
        }
        if (meters < 0) fail("distance")
        return meters
    }

    private fun decimal(): Double = BigDecimal(rawNumber()).toDouble()

    private fun integer(): Int {
        val token = rawNumber()
        if ('.' in token) fail("integer")
        return token.toInt()
    }

    private fun rawNumber(): String {
        val start = index
        if (index >= text.length || !text[index].isDigit()) fail("number")
        while (index < text.length && text[index].isDigit()) index++
        if (index < text.length && text[index] == '.') {
            index++
            if (index >= text.length || !text[index].isDigit()) fail("number")
            while (index < text.length && text[index].isDigit()) index++
        }
        return text.substring(start, index)
    }

    private fun separator(): Boolean {
        if (index >= text.length) return false
        if (text.startsWith(" & ", index)) {
            index += 3
            return true
        }
        fail("separator")
    }

    private fun expect(char: Char) {
        if (!consume(char)) fail("'$char'")
    }

    private fun consume(char: Char): Boolean {
        if (!peek(char)) return false
        index++
        return true
    }

    private fun peek(char: Char): Boolean = index < text.length && text[index] == char

    private fun end() {
        if (index != text.length) fail("trailing input")
    }

    private fun fail(what: String): Nothing {
        throw NotationException("Bad notation at $index ($what) in '$text'")
    }
}
