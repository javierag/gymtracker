package com.jamor.gymtracker.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.jamor.gymtracker.data.ZipExport
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object WorkoutExporter {
    fun share(context: Context, yaml: ByteArray, zip: Boolean) {
        val directory = File(context.cacheDir, "export").apply { mkdirs() }
        val file = if (zip) {
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
            File(directory, "gymtracker-$stamp.zip").also { it.writeBytes(ZipExport.zipWorkouts(yaml)) }
        } else {
            File(directory, "workouts.yaml").also { it.writeBytes(yaml) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = if (zip) "application/zip" else "application/yaml"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Export workouts"))
    }
}
