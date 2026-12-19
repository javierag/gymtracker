package com.jamor.gymtracker

import android.app.Application
import com.jamor.gymtracker.data.WorkoutStore
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant
import java.io.File
import java.util.UUID

class GymTrackerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Application) {
    val store = WorkoutStore(File(context.filesDir, "workouts.yaml"))

    fun now(): Instant = Clock.System.now()

    fun zone(): TimeZone = TimeZone.currentSystemDefault()

    fun today(): LocalDate = now().toLocalDateTime(zone()).date

    fun newId(): String = UUID.randomUUID().toString()
}
