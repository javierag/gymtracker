package com.jamor.gymtracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.jamor.gymtracker.GymTrackerApp
import com.jamor.gymtracker.domain.placesByFrequency
import com.jamor.gymtracker.domain.startWorkout

@Composable
fun PlaceScreen(nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    var place by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    ReloadOnResume { tick++ }
    val places = remember(tick) { container.store.load().placesByFrequency() }

    GymScaffold(title = "Where are you?", onBack = { nav.popBackStack() }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = place,
                onValueChange = { place = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Gym or place") },
                singleLine = true,
            )
            if (places.isEmpty()) {
                Text("No saved places yet. Type one to start.", style = MaterialTheme.typography.bodyLarge)
            } else {
                Text("Used most often", style = MaterialTheme.typography.titleMedium)
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(places, key = { it.name }) { item ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { place = item.name }
                            .padding(vertical = 12.dp),
                    ) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (item.count == 1) "1 workout" else "${item.count} workouts",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            BigButton(
                label = "Start",
                onClick = {
                    val trimmed = place.trim()
                    if (trimmed.isEmpty()) return@BigButton
                    val id = container.newId()
                    container.store.update { it.startWorkout(id, trimmed, container.now()) }
                    nav.navigate(Routes.workout(id, finishOnDone = true)) {
                        popUpTo(Routes.Place) { inclusive = true }
                    }
                },
            )
        }
    }
}
