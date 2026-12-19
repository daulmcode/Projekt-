package com.daulmcode.hrmviewer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CsvLogger(private val context: Context) {

    private var writer: PrintWriter? = null
    private var pendingUri: Uri? = null
    private val timestampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun start(): String {
        val fileName = "hrm_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.csv"
        val path = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startMediaStore(fileName)
        } else {
            startLegacy(fileName)
        }
        writer?.println("zeitstempel,bpm,rr_ms,rmssd_ms")
        return path
    }

    private fun startMediaStore(fileName: String): String {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/HRM Viewer")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Konnte CSV-Datei im Download-Ordner nicht anlegen")
        pendingUri = uri
        val stream = resolver.openOutputStream(uri)
            ?: throw IOException("Konnte CSV-Datei nicht öffnen")
        writer = PrintWriter(BufferedWriter(OutputStreamWriter(stream)))
        return "Download/HRM Viewer/$fileName"
    }

    @Suppress("DEPRECATION")
    private fun startLegacy(fileName: String): String {
        val folder = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "HRM Viewer"
        )
        if (!folder.exists()) {
            folder.mkdirs()
        }
        val file = File(folder, fileName)
        writer = PrintWriter(BufferedWriter(FileWriter(file)))
        return file.absolutePath
    }

    fun log(bpm: Int, rrIntervals: List<Int>, rmssd: Double?) {
        val rrField = rrIntervals.joinToString(" ")
        val rmssdField = rmssd?.let { String.format(Locale.US, "%.1f", it) } ?: ""
        writer?.println("${timestampFormat.format(Date())},$bpm,$rrField,$rmssdField")
        writer?.flush()
    }

    fun stop() {
        try {
            writer?.flush()
            writer?.close()
            pendingUri?.let { uri ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    context.contentResolver.update(uri, values, null, null)
                }
            }
        } finally {
            writer = null
            pendingUri = null
        }
    }
}
