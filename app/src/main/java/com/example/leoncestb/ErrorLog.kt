package com.example.leoncestb

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Keeps the latest errors and crashes on the device, so problems can be reported without Logcat. */
object ErrorLog {
    private const val FILE_NAME = "error_log.txt"
    private const val MAX_BYTES = 200_000L

    @Volatile private var file: File? = null

    /** Call once when the app starts: records crashes from now on. */
    fun init(context: Context) {
        file = File(context.filesDir, FILE_NAME)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            record("CRASH", "${thread.name}: ${error.stackTraceToString().take(4000)}")
            previous?.uncaughtException(thread, error)
        }
    }

    fun record(tag: String, message: String) {
        val f = file ?: return
        runCatching {
            if (f.exists() && f.length() > MAX_BYTES) {
                f.writeText(f.readText().takeLast((MAX_BYTES / 2).toInt()))
            }
            val stamp = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US).format(Date())
            f.appendText("$stamp [$tag] ${message.take(2000)}\n")
        }
    }

    fun read(): String = file?.takeIf { it.exists() }?.let { runCatching { it.readText() }.getOrDefault("") }.orEmpty()

    fun clear() {
        file?.delete()
    }
}
