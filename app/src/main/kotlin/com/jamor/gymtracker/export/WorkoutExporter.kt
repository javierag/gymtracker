package com.jamor.gymtracker.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.jamor.gymtracker.data.ZipExport
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object WorkoutExporter {
    fun share(context: Context, yaml: ByteArray) {
        val directory = File(context.cacheDir, "export").apply { mkdirs() }
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        val file = File(directory, "gymtracker-$stamp.zip")
        file.writeBytes(ZipExport.zipWorkouts(yaml))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Export workouts"))
    }
}
