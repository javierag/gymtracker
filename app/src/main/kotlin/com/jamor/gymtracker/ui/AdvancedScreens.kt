package com.jamor.gymtracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.jamor.gymtracker.GymTrackerApp
import com.jamor.gymtracker.domain.JoinOutcome
import com.jamor.gymtracker.domain.StoredName
import com.jamor.gymtracker.domain.joinExercises
import com.jamor.gymtracker.domain.joinPlaces
import com.jamor.gymtracker.domain.storedExerciseNames
import com.jamor.gymtracker.domain.storedPlaceNames
import com.jamor.gymtracker.model.ExerciseKind
import com.jamor.gymtracker.model.WorkoutLog

@Composable
fun AdvancedScreen(nav: NavController) {
    GymScaffold(title = "Advanced", onBack = { nav.popBackStack() }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Join names that are the same thing, so a typo does not split your history.",
                style = MaterialTheme.typography.bodyLarge,
            )
            BigButton("Join exercise names", onClick = { nav.navigate(Routes.JoinExercises) })
            BigButton("Join place names", onClick = { nav.navigate(Routes.JoinPlaces) })
        }
    }
}

@Composable
fun JoinScreen(exercises: Boolean, nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    var tick by remember { mutableIntStateOf(0) }
    ReloadOnResume { tick++ }
    val log = remember(tick) { container.store.load() }
    val names = if (exercises) log.storedExerciseNames() else log.storedPlaceNames()
    var checked by remember { mutableStateOf(setOf<String>()) }
    var keepName by remember { mutableStateOf("") }
    var keepDirty by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val trimmed = keepName.trim()
    val changes = checked.any { it != trimmed }
    val canJoin = checked.isNotEmpty() && trimmed.isNotEmpty() && changes

    if (confirm) {
        val entries = changedEntries(log, exercises, checked, trimmed)
        val workouts = changedWorkouts(log, exercises, checked, trimmed)
        val body = if (exercises) {
            "Name $entries exercises in $workouts workouts \"$trimmed\"?"
        } else {
            "Use \"$trimmed\" for $workouts workouts?"
        }
        ConfirmDialog(
            title = "Join names",
            body = body,
            confirmLabel = "Join",
            onConfirm = {
                confirm = false
                val outcome = if (exercises) {
                    log.joinExercises(checked, trimmed)
                } else {
                    log.joinPlaces(checked, trimmed)
                }
                when (outcome) {
                    is JoinOutcome.Updated -> {
                        container.store.save(outcome.log)
                        nav.popBackStack()
                    }
                    is JoinOutcome.Unchanged -> nav.popBackStack()
                    is JoinOutcome.Rejected -> error = outcome.message()
                }
            },
            onDismiss = { confirm = false },
        )
    }

    GymScaffold(
        title = if (exercises) "Join exercises" else "Join places",
        onBack = { nav.popBackStack() },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (exercises) {
                    "Check the names that are the same exercise. Sets stay as they are."
                } else {
                    "Check the names that are the same place."
                },
            )
            OutlinedTextField(
                value = keepName,
                onValueChange = {
                    keepName = it
                    keepDirty = true
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name to keep") },
                singleLine = true,
            )
            if (error != null) {
                Text(error!!, color = MaterialTheme.colorScheme.error)
            }
            if (names.isEmpty()) {
                Text("No names yet.", style = MaterialTheme.typography.bodyLarge)
            }
            LazyColumn(Modifier.weight(1f)) {
                items(names, key = { it.name }) { item ->
                    NameRow(
                        item = item,
                        showKind = exercises,
                        checked = item.name in checked,
                        onToggle = {
                            val next = if (item.name in checked) checked - item.name else checked + item.name
                            checked = next
                            if (!keepDirty) keepName = suggestedName(names, next)
                            error = null
                        },
                    )
                }
            }
            BigButton("Join", onClick = { confirm = true }, enabled = canJoin)
        }
    }
}

@Composable
private fun NameRow(item: StoredName, showKind: Boolean, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium)
            val times = if (item.count == 1) "1 time" else "${item.count} times"
            val kind = when {
                !showKind -> null
                item.kind == ExerciseKind.Strength -> "strength"
                item.kind == ExerciseKind.Aerobic -> "aerobic"
                else -> "mixed"
            }
            Text(if (kind == null) times else "$times · $kind", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun suggestedName(names: List<StoredName>, selected: Set<String>): String =
    names.filter { it.name in selected }
        .maxWithOrNull(compareBy<StoredName> { it.count }.thenBy { it.name.lowercase() })
        ?.name
        .orEmpty()

private fun changedEntries(log: WorkoutLog, exercises: Boolean, sources: Set<String>, result: String): Int =
    if (exercises) {
        log.workouts.sumOf { workout -> workout.exercises.count { it.name in sources && it.name != result } }
    } else {
        log.workouts.count { it.place in sources && it.place != result }
    }

private fun changedWorkouts(log: WorkoutLog, exercises: Boolean, sources: Set<String>, result: String): Int =
    if (exercises) {
        log.workouts.count { workout -> workout.exercises.any { it.name in sources && it.name != result } }
    } else {
        changedEntries(log, exercises = false, sources, result)
    }

private fun JoinOutcome.Rejected.message(): String = when (this) {
    JoinOutcome.Rejected.BlankName -> "Enter the name to keep."
    JoinOutcome.Rejected.EmptySelection -> "Choose at least one name."
    JoinOutcome.Rejected.MixedKinds ->
        "These names are not all the same kind of exercise. Strength and aerobic stay separate."
    JoinOutcome.Rejected.OtherKindUsesName -> "That name is already used by the other kind of exercise."
}
