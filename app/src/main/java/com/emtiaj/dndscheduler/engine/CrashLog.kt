package com.emtiaj.dndscheduler.engine

import android.content.Context
import android.os.Build
import com.emtiaj.dndscheduler.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant

/**
 * Keeps the last crash on the phone, so the next time the app opens it can offer to send it.
 *
 * Nothing leaves the phone on its own: no server, no tracking. The person sees the report
 * and sends it by email from their own account if they want to. Before 4.2 the only way to
 * learn about a crash was a screenshot of the phone maker's error dialog.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"
    private const val MAX_CHARS = 12_000

    /** Installs the handler; the phone's own handler still runs afterwards (the app still closes). */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is Handler) return
        Thread.setDefaultUncaughtExceptionHandler(Handler(app, previous))
    }

    private class Handler(val app: Context, val previous: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            runCatching { record(app, e, t.name) }
            previous?.uncaughtException(t, e)
        }
    }

    /** Writes [e] as the last crash. Public for tests. */
    fun record(context: Context, e: Throwable, thread: String = "main", now: Instant = Instant.now()) {
        val sw = StringWriter()
        e.printStackTrace(PrintWriter(sw))
        val text = buildString {
            appendLine("DND Scheduler ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Time: $now")
            appendLine("Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Thread: $thread")
            appendLine()
            append(sw.toString())
        }.take(MAX_CHARS)
        File(context.filesDir, FILE).writeText(text)
    }

    /** The saved crash, or null when there is none. */
    fun pending(context: Context): String? =
        File(context.filesDir, FILE).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }

    /** Forget the saved crash (sent or dismissed). */
    fun clear(context: Context) {
        File(context.filesDir, FILE).delete()
    }
}
