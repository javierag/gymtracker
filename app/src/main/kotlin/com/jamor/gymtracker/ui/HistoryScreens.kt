package com.jamor.gymtracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.jamor.gymtracker.GymTrackerApp
import com.jamor.gymtracker.domain.formatClock
import com.jamor.gymtracker.domain.formatDuration
import com.jamor.gymtracker.domain.inProgress
import com.jamor.gymtracker.domain.otherInProgress
import com.jamor.gymtracker.domain.removeWorkout
import com.jamor.gymtracker.domain.resumeWorkout
import com.jamor.gymtracker.domain.search
import com.jamor.gymtracker.domain.startFrom
import com.jamor.gymtracker.domain.startsOn
import com.jamor.gymtracker.domain.workout
import com.jamor.gymtracker.format.describe
import com.jamor.gymtracker.format.format
import com.jamor.gymtracker.model.Workout
import com.jamor.gymtracker.model.WorkoutLog
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@Composable
fun HistoryScreen(mode: String, initialQuery: String, nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    val manage = mode == "manage"
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialQuery, selection = TextRange(0, initialQuery.length)))
    }
    var tick by remember { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<Workout?>(null) }
    ReloadOnResume { tick++ }
    val log = remember(tick) { container.store.load() }
    val results = remember(log, query.text) { log.search(query.text) }
    val deleting = pendingDelete
    if (deleting != null) {
        ConfirmDialog(
            title = "Remove workout",
            body = "Remove the workout at ${deleting.place}? This cannot be undone.",
            confirmLabel = "Remove",
            onConfirm = {
                container.store.update { it.removeWorkout(deleting.id) }
                pendingDelete = null
                tick++
            },
            onDismiss = { pendingDelete = null },
        )
    }

    GymScaffold(
        title = if (manage) "Workouts" else "Past workouts",
        onBack = { nav.popBackStack() },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions.Default,
            )
            if (results.isEmpty()) {
                Text(
                    if (log.workouts.isEmpty()) "No workouts yet." else "No matching workouts.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(results, key = { it.id }) { workout ->
                    HistoryRow(
                        workout = workout,
                        log = log,
                        manage = manage,
                        today = container.today(),
                        zone = container.zone(),
                        onOpen = { nav.navigate(Routes.detail(workout.id)) },
                        onEdit = { nav.navigate(Routes.workout(workout.id, finishOnDone = false)) },
                        onResume = {
                            if (workout.endedAt != null) {
                                container.store.update { it.resumeWorkout(workout.id) }
                            }
                            nav.navigate(Routes.workout(workout.id, finishOnDone = true))
                        },
                        onNewFrom = {
                            if (log.inProgress() == null) {
                                val id = container.newId()
                                container.store.update { it.startFrom(id, workout.id, container.now()) }
                                nav.navigate(Routes.workout(id, finishOnDone = true))
                            }
                        },
                        onRemove = { pendingDelete = workout },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryRow(
    workout: Workout,
    log: WorkoutLog,
    manage: Boolean,
    today: LocalDate,
    zone: TimeZone,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onResume: () -> Unit,
    onNewFrom: () -> Unit,
    onRemove: () -> Unit,
) {
    val sameDay = workout.startsOn(today, zone)
    val blocked = workout.endedAt != null && log.otherInProgress(workout.id) != null
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
            Text(formatClock(workout.startedAt, zone), style = MaterialTheme.typography.titleMedium)
            Text(workout.place)
            val duration = workout.endedAt?.let { formatDuration(workout.startedAt, it) } ?: "In progress"
            val names = workout.exercises.joinToString(", ") { it.name }.ifBlank { "No exercises" }
            Text("$duration · $names", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (workout.tags.isNotEmpty()) {
                Text(workout.tags.joinToString(", "), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (manage) {
            val anotherOpen = log.inProgress() != null
            FlowRow {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onRemove) { Text("Remove") }
                if (sameDay) {
                    TextButton(onClick = onResume, enabled = !blocked) { Text("Resume") }
                }
                TextButton(onClick = onNewFrom, enabled = !anotherOpen) { Text("New from this") }
            }
            if (sameDay && blocked) {
                Text(
                    "Finish the open workout before resuming this one.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (anotherOpen) {
                Text(
                    "Finish the open workout before starting another.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun WorkoutDetailScreen(workoutId: String, nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    var tick by remember { mutableIntStateOf(0) }
    ReloadOnResume { tick++ }
    val workout = remember(tick, workoutId) { container.store.load().workout(workoutId) }
    val zone = container.zone()

    GymScaffold(title = "Workout", onBack = { nav.popBackStack() }) { padding ->
        if (workout == null) {
            Column(Modifier.padding(padding).padding(16.dp)) {
                Text("This workout is no longer on the device.")
            }
            return@GymScaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(workout.place, style = MaterialTheme.typography.headlineSmall)
            Text("Started ${formatClock(workout.startedAt, zone)}")
            val endedAt = workout.endedAt
            if (endedAt != null) {
                Text("Ended ${formatClock(endedAt, zone)}")
                Text(formatDuration(workout.startedAt, endedAt))
            } else {
                Text("In progress")
            }
            if (workout.tags.isNotEmpty()) {
                Text(workout.tags.joinToString(", "))
            }
            if (workout.exercises.isEmpty()) {
                Text("No exercises.")
            }
            workout.exercises.forEach { exercise ->
                Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                Text(format(exercise).ifBlank { "No sets" })
                exercise.sets.forEach { set ->
                    Text(describe(set), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
