package com.jamor.gymtracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import com.jamor.gymtracker.AppContainer
import com.jamor.gymtracker.GymTrackerApp
import com.jamor.gymtracker.domain.replaceExercise
import com.jamor.gymtracker.domain.workout
import com.jamor.gymtracker.format.describe
import com.jamor.gymtracker.format.formatMinutes
import com.jamor.gymtracker.format.formatNumber
import com.jamor.gymtracker.model.Exercise
import com.jamor.gymtracker.model.ExerciseKind
import com.jamor.gymtracker.model.ExerciseSet
import java.math.BigDecimal

internal enum class DistanceUnit(val label: String) { Meters("m"), Kilometers("km") }

class ExerciseViewModel(
    private val container: AppContainer,
    private val workoutId: String,
    private val exerciseId: String,
) : ViewModel() {
    var exercise by mutableStateOf<Exercise?>(null)
        private set
    var weight by mutableStateOf("")
    var reps by mutableStateOf("")
    var level by mutableStateOf("")
    var time by mutableStateOf("")
    var distance by mutableStateOf("")
    internal var distanceUnit by mutableStateOf(DistanceUnit.Kilometers)
    var editingIndex by mutableStateOf<Int?>(null)
    var addedIndex by mutableStateOf<Int?>(null)
        private set
    var formError by mutableStateOf<String?>(null)

    init {
        reload()
    }

    fun reload() {
        exercise = container.store.load().workout(workoutId)?.exercises?.find { it.id == exerciseId }
    }

    fun addOrSave() {
        val current = exercise ?: return
        val built = try {
            buildSet(current.kind)
        } catch (error: IllegalArgumentException) {
            formError = error.message
            return
        }
        val sets = current.sets.toMutableList()
        val index = editingIndex
        val adding = index == null || index !in sets.indices
        if (adding) {
            sets += built
            addedIndex = sets.lastIndex
            if (current.kind == ExerciseKind.Aerobic) time = ""
        } else {
            sets[index] = built
            editingIndex = null
            addedIndex = index
        }
        formError = null
        persist(current.copy(sets = sets))
    }

    fun clearAddedHighlight() {
        addedIndex = null
    }

    fun edit(index: Int) {
        when (val set = exercise?.sets?.getOrNull(index)) {
            is ExerciseSet.Strength -> {
                weight = formatNumber(set.weight)
                reps = set.reps.toString()
            }
            is ExerciseSet.Aerobic -> {
                level = set.level.toString()
                val seconds = set.seconds
                time = if (seconds == null) "" else formatMinutes(seconds)
                val meters = set.meters
                if (meters == null) {
                    distance = ""
                } else {
                    val (value, unit) = splitDistance(meters)
                    distance = value
                    distanceUnit = unit
                }
            }
            null -> return
        }
        editingIndex = index
        formError = null
    }

    fun cancelEdit() {
        editingIndex = null
        formError = null
    }

    fun remove(index: Int) {
        val current = exercise ?: return
        persist(current.copy(sets = current.sets.filterIndexed { i, _ -> i != index }))
        when (val editing = editingIndex) {
            null -> Unit
            index -> editingIndex = null
            in (index + 1)..Int.MAX_VALUE -> editingIndex = editing - 1
        }
        when (val added = addedIndex) {
            null -> Unit
            index -> addedIndex = null
            in (index + 1)..Int.MAX_VALUE -> addedIndex = added - 1
        }
    }

    private fun persist(updated: Exercise) {
        container.store.update { it.replaceExercise(workoutId, updated) }
        exercise = updated
    }

    private fun buildSet(kind: ExerciseKind): ExerciseSet = when (kind) {
        ExerciseKind.Strength -> ExerciseSet.Strength(
            weight = parseDecimal(weight, "Weight") { it >= BigDecimal.ZERO } ?: throw IllegalArgumentException("Enter a weight of 0 or more."),
            reps = parseInt(reps, minimum = 1, label = "Reps") ?: throw IllegalArgumentException("Enter at least 1 rep."),
        )
        ExerciseKind.Aerobic -> {
            val parsedLevel = parseInt(level, minimum = 0, label = "Level") ?: throw IllegalArgumentException("Enter a level of 0 or more.")
            val seconds = parseOptionalTime()
            val meters = parseOptionalDistance()
            if (seconds == null && meters == null) throw IllegalArgumentException("Enter a time or a distance.")
            ExerciseSet.Aerobic(parsedLevel, seconds, meters)
        }
    }

    private fun parseOptionalTime(): Int? {
        if (time.isBlank()) return null
        val number = try {
            BigDecimal(time.trim())
        } catch (_: NumberFormatException) {
            throw IllegalArgumentException("Enter a time.")
        }
        if (number < BigDecimal.ZERO) throw IllegalArgumentException("Time has to be 0 or more.")
        val seconds = number.multiply(BigDecimal(60))
        if (seconds.stripTrailingZeros().scale() > 0) {
            throw IllegalArgumentException("That fraction is too fine. 3.5 minutes works.")
        }
        return try {
            seconds.intValueExact()
        } catch (_: ArithmeticException) {
            throw IllegalArgumentException("That time is too long.")
        }
    }

    private fun parseOptionalDistance(): Int? {
        if (distance.isBlank()) return null
        val number = try {
            BigDecimal(distance.trim())
        } catch (_: NumberFormatException) {
            throw IllegalArgumentException("Enter a distance.")
        }
        val meters = if (distanceUnit == DistanceUnit.Kilometers) number.multiply(BigDecimal(1000)) else number
        if (meters <= BigDecimal.ZERO) throw IllegalArgumentException("Distance has to be greater than 0.")
        if (meters.stripTrailingZeros().scale() > 0) throw IllegalArgumentException("Distance has to be a whole number of meters.")
        return try {
            meters.intValueExact()
        } catch (_: ArithmeticException) {
            throw IllegalArgumentException("That distance is too large.")
        }
    }
}

private fun parseDecimal(text: String, label: String, valid: (BigDecimal) -> Boolean): Double? {
    if (text.isBlank()) return null
    val number = try {
        BigDecimal(text.trim())
    } catch (_: NumberFormatException) {
        throw IllegalArgumentException("Enter a $label as a number.")
    }
    if (!valid(number)) return null
    return number.toDouble()
}

private fun parseInt(text: String, minimum: Int, label: String): Int? {
    if (text.isBlank()) return null
    val number = text.trim().toIntOrNull() ?: throw IllegalArgumentException("Enter $label as a whole number.")
    if (number < minimum) return null
    return number
}

private fun splitDistance(meters: Int): Pair<String, DistanceUnit> {
    if (meters >= 1000 && meters % 100 == 0) {
        val tenths = meters / 100
        val text = if (tenths % 10 == 0) (tenths / 10).toString() else "${tenths / 10}.${tenths % 10}"
        return text to DistanceUnit.Kilometers
    }
    return meters.toString() to DistanceUnit.Meters
}

@Composable
fun ExerciseScreen(workoutId: String, exerciseId: String, nav: NavController) {
    val container = (LocalContext.current.applicationContext as GymTrackerApp).container
    val vm = appViewModel(key = exerciseId) { ExerciseViewModel(container, workoutId, exerciseId) }
    ReloadOnResume(vm::reload)
    val exercise = vm.exercise
    val highlighted = vm.addedIndex
    LaunchedEffect(highlighted) {
        if (highlighted != null) {
            delay(1200)
            vm.clearAddedHighlight()
        }
    }

    GymScaffold(title = "Exercise", onBack = { nav.popBackStack() }) { padding ->
        if (exercise == null) {
            Column(Modifier.padding(padding).padding(16.dp)) {
                Text("This exercise is no longer in the workout.")
            }
            return@GymScaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(exercise.name, style = MaterialTheme.typography.headlineSmall)
            Text(if (exercise.kind == ExerciseKind.Aerobic) "Aerobic" else "Strength")
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SetForm(vm, exercise.kind)
                if (exercise.sets.isEmpty()) {
                    Text("No sets yet.", style = MaterialTheme.typography.bodyLarge)
                }
                exercise.sets.forEachIndexed { index, set ->
                    val highlight = index == vm.addedIndex
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(if (highlight) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            describe(set),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (highlight) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        IconButton(onClick = { vm.edit(index) }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit set ${index + 1}")
                        }
                        IconButton(onClick = { vm.remove(index) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove set ${index + 1}")
                        }
                    }
                }
            }
            BigButton(
                "Past workouts",
                onClick = { nav.navigate(Routes.history("browse", exercise.name)) },
            )
            BigButton("Done", destructive = true, onClick = { nav.popBackStack() })
        }
    }
}

@Composable
private fun SetForm(vm: ExerciseViewModel, kind: ExerciseKind) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (kind == ExerciseKind.Strength) {
            NumberField("Weight (kg)", vm.weight, KeyboardType.Decimal) { vm.weight = it }
            NumberField("Reps", vm.reps, KeyboardType.Number) { vm.reps = it }
        } else {
            NumberField("Level", vm.level, KeyboardType.Number) { vm.level = it }
            NumberField("Minutes", vm.time, KeyboardType.Decimal) { vm.time = it }
            Text("Minutes, such as 3.5. Leave blank when you did not record it.")
            NumberField("Distance", vm.distance, KeyboardType.Decimal) { vm.distance = it }
            ChoiceRow(DistanceUnit.entries, vm.distanceUnit, { it.label }) { vm.distanceUnit = it }
        }
        if (vm.formError != null) {
            Text(vm.formError!!, color = MaterialTheme.colorScheme.error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BigButton(
                label = if (vm.editingIndex == null) "Add set" else "Save set",
                onClick = vm::addOrSave,
                modifier = Modifier.weight(1f),
            )
        }
        if (vm.editingIndex != null) {
            TextButton(onClick = vm::cancelEdit) { Text("Cancel edit") }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, keyboard: KeyboardType, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
    )
}

@Composable
private fun <T> ChoiceRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
            )
        }
    }
}
