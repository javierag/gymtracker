package com.jamor.gymtracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import com.jamor.gymtracker.GymTrackerApp
import com.jamor.gymtracker.domain.endWorkout
import com.jamor.gymtracker.domain.formatClock
import com.jamor.gymtracker.domain.recentTags
import com.jamor.gymtracker.domain.removeExercise
import com.jamor.gymtracker.domain.setTags
import com.jamor.gymtracker.domain.workout
import com.jamor.gymtracker.format.format
import com.jamor.gymtracker.model.Exercise
import com.jamor.gymtracker.model.Workout

class WorkoutViewModel(
    private val container: com.jamor.gymtracker.AppContainer,
    private val workoutId: String,
) : ViewModel() {
    var workout by mutableStateOf<Workout?>(null)
        private set
    var suggestions by mutableStateOf<List<String>>(emptyList())
        private set
    var pendingRemove by mutableStateOf<Exercise?>(null)

    init {
        reload()
    }

    fun reload() {
        val log = container.store.load()
        workout = log.workout(workoutId)
        suggestions = log.recentTags()
    }

    fun setTags(tags: List<String>) {
        container.store.update { it.setTags(workoutId, tags) }
        reload()
    }

    fun removePending() {
        val exercise = pendingRemove ?: return
        container.store.update { it.removeExercise(workoutId, exercise.id) }
        pendingRemove = null
        reload()
    }

    fun finish() {
        container.store.update { it.endWorkout(workoutId, container.now()) }
    }
}

@Composable
fun WorkoutScreen(workoutId: String, finishOnDone: Boolean, nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    val vm = appViewModel(key = "$workoutId-$finishOnDone") { WorkoutViewModel(container, workoutId) }
    ReloadOnResume(vm::reload)
    val workout = vm.workout
    val pending = vm.pendingRemove
    if (pending != null) {
        ConfirmDialog(
            title = "Remove exercise",
            body = "Remove ${pending.name} from this workout?",
            confirmLabel = "Remove",
            onConfirm = vm::removePending,
            onDismiss = { vm.pendingRemove = null },
        )
    }

    GymScaffold(title = "Workout", onBack = { nav.popBackStack() }) { padding ->
        if (workout == null) {
            Column(Modifier.padding(padding).padding(16.dp)) {
                Text("This workout is no longer on the device.")
            }
            return@GymScaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(workout.place, style = MaterialTheme.typography.headlineSmall)
                Text("Started ${formatClock(workout.startedAt, container.zone())}")
                val endedAt = workout.endedAt
                if (endedAt != null) {
                    Text("Ended ${formatClock(endedAt, container.zone())}")
                    if (!finishOnDone) Text("Editing a past workout. Done keeps the original times.")
                }
                TagEditor(
                    tags = workout.tags,
                    suggestions = vm.suggestions,
                    onChange = vm::setTags,
                )
                BigButton("Start exercise", onClick = { nav.navigate(Routes.newExercise(workout.id)) })
                if (workout.exercises.isEmpty()) {
                    Text("No exercises yet.", style = MaterialTheme.typography.bodyLarge)
                }
                workout.exercises.forEach { exercise ->
                    ExerciseRow(
                        exercise = exercise,
                        onEdit = { nav.navigate(Routes.exercise(workout.id, exercise.id)) },
                        onRemove = { vm.pendingRemove = exercise },
                    )
                }
            }
            BigButton("Past workouts", onClick = { nav.navigate(Routes.history("browse", "")) })
            BigButton(
                label = "Done",
                destructive = true,
                onClick = {
                    if (finishOnDone) vm.finish()
                    nav.popBackStack()
                },
            )
        }
    }
}

@Composable
private fun ExerciseRow(exercise: Exercise, onEdit: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(exercise.name, style = MaterialTheme.typography.titleMedium)
            Text(format(exercise).ifBlank { "No sets" }, style = MaterialTheme.typography.bodyLarge)
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit ${exercise.name}")
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Delete, contentDescription = "Remove ${exercise.name}")
        }
    }
}
