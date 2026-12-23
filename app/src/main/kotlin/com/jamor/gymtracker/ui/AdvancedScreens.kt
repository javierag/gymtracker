package com.jamor.gymtracker.ui

import android.content.ActivityNotFoundException
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.jamor.gymtracker.domain.joinTags
import com.jamor.gymtracker.domain.storedExerciseNames
import com.jamor.gymtracker.domain.storedPlaceNames
import com.jamor.gymtracker.domain.storedTagNames
import com.jamor.gymtracker.export.WorkoutExporter
import com.jamor.gymtracker.model.ExerciseKind
import com.jamor.gymtracker.model.WorkoutLog
import kotlinx.coroutines.launch

enum class JoinKind { Exercises, Places, Tags }

@Composable
fun AdvancedScreen(nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var zip by rememberSaveable { mutableStateOf(false) }

    GymScaffold(title = "More", onBack = { nav.popBackStack() }, snackbarHostState = snackbar) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Share a copy of your workouts. Leave zip off to share the YAML file itself.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(
                Modifier.fillMaxWidth().clickable { zip = !zip },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = zip, onCheckedChange = { zip = it })
                Text("Zip the file")
            }
            BigButton("Export", onClick = {
                try {
                    WorkoutExporter.share(context, container.store.readBytes(), zip)
                } catch (_: ActivityNotFoundException) {
                    scope.launch { snackbar.showSnackbar("No app can share the export") }
                } catch (error: Exception) {
                    scope.launch { snackbar.showSnackbar(error.message ?: "Export failed") }
                }
            })
            Text(
                "Join names or tags that are the same thing, so a typo does not split your history.",
                style = MaterialTheme.typography.bodyLarge,
            )
            BigButton("Join exercise names", onClick = { nav.navigate(Routes.JoinExercises) })
            BigButton("Join place names", onClick = { nav.navigate(Routes.JoinPlaces) })
            BigButton("Join tag names", onClick = { nav.navigate(Routes.JoinTags) })
        }
    }
}

@Composable
fun JoinScreen(kind: JoinKind, nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    var tick by remember { mutableIntStateOf(0) }
    ReloadOnResume { tick++ }
    val log = remember(tick) { container.store.load() }
    val names = when (kind) {
        JoinKind.Exercises -> log.storedExerciseNames()
        JoinKind.Places -> log.storedPlaceNames()
        JoinKind.Tags -> log.storedTagNames()
    }
    var checked by remember { mutableStateOf(setOf<String>()) }
    var keepName by remember { mutableStateOf("") }
    var keepDirty by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<JoinOutcome.Updated?>(null) }
    val trimmed = keepName.trim()
    val changes = checked.any { it != trimmed }
    val canJoin = checked.isNotEmpty() && trimmed.isNotEmpty() && changes
    val ready = pending

    if (ready != null) {
        ConfirmDialog(
            title = "Join names",
            body = confirmBody(kind, trimmed, ready.entries, ready.workouts),
            confirmLabel = "Join",
            onConfirm = {
                pending = null
                container.store.save(ready.log)
                nav.popBackStack()
            },
            onDismiss = { pending = null },
        )
    }

    GymScaffold(title = kind.title(), onBack = { nav.popBackStack() }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(kind.help())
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
                Text(
                    if (kind == JoinKind.Tags) "No tags yet." else "No names yet.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            LazyColumn(Modifier.weight(1f)) {
                items(names, key = { it.name }) { item ->
                    NameRow(
                        item = item,
                        showKind = kind == JoinKind.Exercises,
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
            BigButton(
                "Join",
                onClick = {
                    when (val outcome = joinSelection(log, kind, checked, trimmed)) {
                        is JoinOutcome.Updated -> pending = outcome
                        is JoinOutcome.Unchanged -> nav.popBackStack()
                        is JoinOutcome.Rejected -> error = outcome.message()
                    }
                },
                enabled = canJoin,
            )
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

private fun joinSelection(log: WorkoutLog, kind: JoinKind, sources: Set<String>, result: String): JoinOutcome =
    when (kind) {
        JoinKind.Exercises -> log.joinExercises(sources, result)
        JoinKind.Places -> log.joinPlaces(sources, result)
        JoinKind.Tags -> log.joinTags(sources, result)
    }

private fun confirmBody(kind: JoinKind, name: String, entries: Int, workouts: Int): String = when (kind) {
    JoinKind.Exercises -> "Name $entries exercises in $workouts workouts \"$name\"?"
    JoinKind.Places -> "Use \"$name\" for $workouts workouts?"
    JoinKind.Tags -> "Use \"$name\" for $entries tags in $workouts workouts?"
}

private fun JoinKind.title(): String = when (this) {
    JoinKind.Exercises -> "Join exercises"
    JoinKind.Places -> "Join places"
    JoinKind.Tags -> "Join tags"
}

private fun JoinKind.help(): String = when (this) {
    JoinKind.Exercises -> "Check the names that are the same exercise. Sets stay as they are."
    JoinKind.Places -> "Check the names that are the same place."
    JoinKind.Tags -> "Check the tags that are the same. Each workout keeps one spelling."
}

private fun JoinOutcome.Rejected.message(): String = when (this) {
    JoinOutcome.Rejected.BlankName -> "Enter the name to keep."
    JoinOutcome.Rejected.EmptySelection -> "Choose at least one name."
    JoinOutcome.Rejected.MixedKinds ->
        "These names are not all the same kind of exercise. Strength and aerobic stay separate."
    JoinOutcome.Rejected.OtherKindUsesName -> "That name is already used by the other kind of exercise."
}
