package com.jamor.gymtracker.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

object Routes {
    const val Home = "home"
    const val Place = "place"
    const val Advanced = "advanced"
    const val JoinExercises = "join/exercises"
    const val JoinPlaces = "join/places"
    const val JoinTags = "join/tags"
    const val WorkoutPattern = "workout/{workoutId}?finishOnDone={finishOnDone}"
    const val NewExercisePattern = "new-exercise/{workoutId}"
    const val ExercisePattern = "exercise/{workoutId}/{exerciseId}"
    const val HistoryPattern = "history?mode={mode}&query={query}"
    const val DetailPattern = "workout-detail/{workoutId}"

    fun workout(id: String, finishOnDone: Boolean) = "workout/$id?finishOnDone=$finishOnDone"

    fun newExercise(workoutId: String) = "new-exercise/$workoutId"

    fun exercise(workoutId: String, exerciseId: String) = "exercise/$workoutId/$exerciseId"

    fun history(mode: String, query: String) = "history?mode=$mode&query=${Uri.encode(query)}"

    fun detail(id: String) = "workout-detail/$id"
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.Home) {
        composable(Routes.Home) { HomeScreen(nav) }
        composable(Routes.Place) { PlaceScreen(nav) }
        composable(Routes.Advanced) { AdvancedScreen(nav) }
        composable(Routes.JoinExercises) { JoinScreen(JoinKind.Exercises, nav) }
        composable(Routes.JoinPlaces) { JoinScreen(JoinKind.Places, nav) }
        composable(Routes.JoinTags) { JoinScreen(JoinKind.Tags, nav) }
        composable(
            route = Routes.WorkoutPattern,
            arguments = listOf(
                navArgument("workoutId") { type = NavType.StringType },
                navArgument("finishOnDone") {
                    type = NavType.BoolType
                    defaultValue = true
                },
            ),
        ) { entry ->
            WorkoutScreen(
                workoutId = entry.arguments?.getString("workoutId").orEmpty(),
                finishOnDone = entry.arguments?.getBoolean("finishOnDone") ?: true,
                nav = nav,
            )
        }
        composable(
            route = Routes.NewExercisePattern,
            arguments = listOf(navArgument("workoutId") { type = NavType.StringType }),
        ) { entry ->
            NewExerciseScreen(entry.arguments?.getString("workoutId").orEmpty(), nav)
        }
        composable(
            route = Routes.ExercisePattern,
            arguments = listOf(
                navArgument("workoutId") { type = NavType.StringType },
                navArgument("exerciseId") { type = NavType.StringType },
            ),
        ) { entry ->
            ExerciseScreen(
                workoutId = entry.arguments?.getString("workoutId").orEmpty(),
                exerciseId = entry.arguments?.getString("exerciseId").orEmpty(),
                nav = nav,
            )
        }
        composable(
            route = Routes.HistoryPattern,
            arguments = listOf(
                navArgument("mode") {
                    type = NavType.StringType
                    defaultValue = "manage"
                },
                navArgument("query") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            HistoryScreen(
                mode = entry.arguments?.getString("mode") ?: "manage",
                initialQuery = entry.arguments?.getString("query").orEmpty(),
                nav = nav,
            )
        }
        composable(
            route = Routes.DetailPattern,
            arguments = listOf(navArgument("workoutId") { type = NavType.StringType }),
        ) { entry ->
            WorkoutDetailScreen(entry.arguments?.getString("workoutId").orEmpty(), nav)
        }
    }
}
