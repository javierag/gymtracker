package com.jamor.gymtracker.data

import com.jamor.gymtracker.model.WorkoutLog
import java.io.File

class WorkoutStore(
    private val file: File,
    private val codec: WorkoutCodec = WorkoutCodec(),
) {
    private val lock = Any()

    fun load(): WorkoutLog = synchronized(lock) { read() }

    fun save(log: WorkoutLog) = synchronized(lock) { write(log) }

    fun update(transform: (WorkoutLog) -> WorkoutLog): WorkoutLog = synchronized(lock) {
        val updated = transform(read())
        write(updated)
        updated
    }

    fun readBytes(): ByteArray = synchronized(lock) {
        if (!file.exists()) codec.encode(WorkoutLog()).toByteArray(Charsets.UTF_8)
        else file.readBytes()
    }

    private fun read(): WorkoutLog {
        if (!file.exists() || file.length() == 0L) return WorkoutLog()
        return codec.decode(file.readText(Charsets.UTF_8))
    }

    private fun write(log: WorkoutLog) {
        val directory = file.parentFile ?: error("Workout file has no directory")
        directory.mkdirs()
        val temporary = File(directory, "${file.name}.tmp")
        temporary.writeText(codec.encode(log), Charsets.UTF_8)
        if (!temporary.renameTo(file)) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
    }
}
