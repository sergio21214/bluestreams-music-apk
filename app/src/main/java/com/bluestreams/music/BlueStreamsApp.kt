package com.bluestreams.music

import android.app.Application
import android.os.Build
import com.bluestreams.music.service.MediaConnection
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BlueStreamsApp : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashHandler()
        MediaConnection.init(this)
    }

    /**
     * Captures uncaught exceptions (e.g. the app "closing" during playback) so
     * the stack trace can be shown on the next launch via [CrashStore].
     * Installed before any other initialization.
     */
    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val stack = StringWriter().also { throwable.printStackTrace(PrintWriter(it)) }
                val report = buildString {
                    append("Thread: ").append(thread.name).append('\n')
                    append("Device: ").append(Build.MODEL)
                        .append(" · Android ").append(Build.VERSION.RELEASE).append('\n')
                    append("Time: ").append(
                        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                    ).append('\n')
                    append("Exception: ").append(throwable.javaClass.name).append('\n')
                    append(stack.toString())
                }
                CrashStore.save(this, report)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}