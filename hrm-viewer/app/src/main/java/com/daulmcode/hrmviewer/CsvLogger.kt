package com.daulmcode.hrmviewer

import android.content.Context
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CsvLogger(context: Context) {

    private val file: File
    private var writer: PrintWriter? = null
    private val timestampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    init {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        file = File(dir, "hrm_$stamp.csv")
    }

    fun start(): String {
        writer = PrintWriter(BufferedWriter(FileWriter(file)))
        writer?.println("zeitstempel,bpm,rr_ms,rmssd_ms")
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
        } finally {
            writer = null
        }
    }
}
