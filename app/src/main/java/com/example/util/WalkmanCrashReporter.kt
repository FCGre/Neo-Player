package com.example.util

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Zero-permission on-device crash tombstone recorder.
 * Captures the latest uncaught exception cleanly before delegating to the system handler
 * so rare device-specific crashes can be viewed, copied, or cleared directly in Settings.
 */
object WalkmanCrashReporter {

    private const val CRASH_FILE_NAME = "walkman_last_crash.txt"
    private const val MAX_REPORT_CHARS = 12_000

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            installed = true
            val appCtx = context.applicationContext
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    val report = buildCrashReport(thread, throwable)
                    File(appCtx.filesDir, CRASH_FILE_NAME).writeText(report)
                } catch (_: Throwable) {
                }
                previous?.uncaughtException(thread, throwable)
            }
        }
    }

    internal fun buildCrashReport(thread: Thread, throwable: Throwable): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val abis = Build.SUPPORTED_ABIS?.joinToString(",") ?: "unknown"
        return buildString {
            appendLine("Walkman Crash Tombstone")
            appendLine("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Time: $ts")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: $abis")
            appendLine("Thread: ${thread.name}")
            appendLine("---")
            append(sw.toString())
        }.take(MAX_REPORT_CHARS)
    }

    fun readLastCrash(context: Context): String? {
        return runCatching {
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (file.exists() && file.length() > 0L) file.readText() else null
        }.getOrNull()
    }

    fun clearLastCrash(context: Context) {
        try {
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (file.exists()) file.delete()
        } catch (_: Throwable) {
        }
    }
}
