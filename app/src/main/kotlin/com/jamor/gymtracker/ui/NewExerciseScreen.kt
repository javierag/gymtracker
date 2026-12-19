package com.jamor.gymtracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.jamor.gymtracker.domain.addExercise
import com.jamor.gymtracker.domain.exerciseCatalog
import com.jamor.gymtracker.domain.latestPerformance
import com.jamor.gymtracker.model.Exercise
import com.jamor.gymtracker.model.ExerciseKind

@Composable
fun NewExerciseScreen(workoutId: String, nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    var name by remember { mutableStateOf("") }
    var aerobic by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    ReloadOnResume { tick++ }
    val catalog = remember(tick) { container.store.load().exerciseCatalog() }
    val match = catalog.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
    val kindLocked = match != null
    val selectedAerobic = if (match != null) match.kind == ExerciseKind.Aerobic else aerobic

    GymScaffold(title = "New exercise", onBack = { nav.popBackStack() }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Exercise name") },
                singleLine = true,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Aerobic", style = MaterialTheme.typography.titleMedium)
                Switch(
                    checked = selectedAerobic,
                    onCheckedChange = { aerobic = it },
                    enabled = !kindLocked,
                )
            }
            if (kindLocked) {
                Text("This name is already used, so the kind stays the same.")
            }
            if (catalog.isEmpty()) {
                Text("No saved exercises yet.", style = MaterialTheme.typography.bodyLarge)
            } else {
                Text("Used most often", style = MaterialTheme.typography.titleMedium)
            }
            LazyColumn(Modifier.weight(1f)) {
                items(catalog, key = { it.name }) { stat ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { name = stat.name }
                            .padding(vertical = 12.dp),
                    ) {
                        Text(stat.name, style = MaterialTheme.typography.titleMedium)
                        val kind = if (stat.kind == ExerciseKind.Aerobic) "Aerobic" else "Strength"
                        val times = if (stat.count == 1) "1 time" else "${stat.count} times"
                        Text("$kind · $times", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            BigButton(
                label = "Continue",
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) return@BigButton
                    val log = container.store.load()
                    val known = log.exerciseCatalog().firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
                    val displayName = known?.name ?: trimmed
                    val kind = known?.kind ?: if (aerobic) ExerciseKind.Aerobic else ExerciseKind.Strength
                    val sets = log.latestPerformance(displayName)?.sets.orEmpty()
                    val exerciseId = container.newId()
                    container.store.update {
                        it.addExercise(
                            workoutId,
                            Exercise(id = exerciseId, name = displayName, kind = kind, sets = sets),
                        )
                    }
                    nav.navigate(Routes.exercise(workoutId, exerciseId)) {
                        popUpTo(Routes.NewExercisePattern) { inclusive = true }
                    }
                },
            )
        }
    }
}
