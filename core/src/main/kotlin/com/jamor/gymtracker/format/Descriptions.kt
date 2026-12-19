package com.jamor.gymtracker.format

import com.jamor.gymtracker.model.ExerciseSet

fun describe(set: ExerciseSet): String = when (set) {
    is ExerciseSet.Strength -> {
        val reps = if (set.reps == 1) "rep" else "reps"
        "${formatNumber(set.weight)} kg × ${set.reps} $reps"
    }
    is ExerciseSet.Aerobic -> {
        val parts = mutableListOf("Level ${set.level}")
        if (set.seconds != null) parts += describeDuration(set.seconds)
        if (set.meters != null) parts += describeDistance(set.meters)
        parts.joinToString(", ")
    }
}

fun describeDuration(seconds: Int): String = when {
    seconds == 0 -> "0 sec"
    seconds % 3600 == 0 -> {
        val hours = seconds / 3600
        if (hours == 1) "1 hr" else "$hours hr"
    }
    seconds % 60 == 0 -> {
        val minutes = seconds / 60
        if (minutes == 1) "1 min" else "$minutes min"
    }
    seconds == 1 -> "1 sec"
    else -> "$seconds sec"
}

fun describeDistance(meters: Int): String {
    val compact = formatDistance(meters)
    return when {
        compact.endsWith("km") -> compact.removeSuffix("km") + " km"
        compact.endsWith("m") -> compact.removeSuffix("m") + " m"
        else -> compact
    }
}
