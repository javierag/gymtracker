package com.jamor.gymtracker.data

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ZipExport {
    const val ENTRY_NAME = "workouts.yaml"

    fun zipWorkouts(yaml: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(ENTRY_NAME))
            zip.write(yaml)
            zip.closeEntry()
        }
        return output.toByteArray()
    }
}
