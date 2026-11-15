package com.zouhu.speedlimit.data.nav

import android.content.Context
import android.os.Build
import android.util.Log
import com.zouhu.speedlimit.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Debug-only file trace for navigation lifecycle transitions. */
internal object NavTrace {
    private val lock = Any()
    private val clock = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
    @Volatile
    private var file: File? = null

    fun init(context: Context) {
        if (file != null) return
        synchronized(lock) {
            if (file != null) return
            val dir = context.getExternalFilesDir("diag") ?: File(context.filesDir, "diag")
            dir.mkdirs()
            file = File(dir, "nav-trace.log")
            log(
                "APP",
                "version=${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE}) " +
                    "device=${Build.MANUFACTURER} ${Build.MODEL} android=${Build.VERSION.RELEASE} " +
                    "sdk=${Build.VERSION.SDK_INT}",
            )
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
