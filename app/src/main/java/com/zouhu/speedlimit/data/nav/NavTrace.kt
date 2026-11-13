package com.zouhu.speedlimit.data.nav

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Debug-only file trace for navigation lifecycle transitions. */
internal object NavTrace {
    private val lock = Any()
    private val clock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    @Volatile
    private var file: File? = null

    fun init(context: Context) {
        if (file != null) return
        synchronized(lock) {
            if (file != null) return
            val dir = context.getExternalFilesDir("diag") ?: File(context.filesDir, "diag")
            dir.mkdirs()
            file = File(dir, "nav-trace.log")
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                log("CRASH", "thread=${thread.name} ${throwable.stackTraceToString()}")
                if (previous != null) {
                    previous.uncaughtException(thread, throwable)
                } else {
                    throw throwable
                }
            }
        }
    }

    fun log(tag: String, message: String) {
        val line = "${clock.format(Date())} [$tag] $message"
        Log.i("VeloraNavTrace", line)
        synchronized(lock) {
            runCatching { file?.appendText(line + "\n") }
        }
    }
}
