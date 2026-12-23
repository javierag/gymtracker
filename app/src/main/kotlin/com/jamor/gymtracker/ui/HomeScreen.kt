package com.jamor.gymtracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.jamor.gymtracker.GymTrackerApp
import com.jamor.gymtracker.data.WorkoutFileException
import com.jamor.gymtracker.domain.inProgress

@Composable
fun HomeScreen(nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    var fileError by remember { mutableStateOf<String?>(null) }

    GymScaffold(title = "wheelofpain") { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Log a workout, or look back at old ones.",
                style = MaterialTheme.typography.bodyLarge,
            )
            if (fileError != null) {
                Text(fileError!!, color = MaterialTheme.colorScheme.error)
            }
            BigButton("Start workout", onClick = {
                try {
                    val open = container.store.load().inProgress()
                    if (open != null) {
                        nav.navigate(Routes.workout(open.id, finishOnDone = true))
                    } else {
                        nav.navigate(Routes.Place)
                    }
                } catch (error: WorkoutFileException) {
                    fileError = error.message
                }
            })
            BigButton("View workouts", onClick = { nav.navigate(Routes.history("manage", "")) })
            BigButton("More", onClick = { nav.navigate(Routes.Advanced) })
        }
    }
}
