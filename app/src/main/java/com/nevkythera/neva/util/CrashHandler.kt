/**
 * Global uncaught-exception handler that writes a crash report and launches the crash screen.
 */

package com.nevkythera.neva.util

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import com.nevkythera.neva.CrashActivity
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

object CrashHandler : Thread.UncaughtExceptionHandler {
    const val EXTRA_SHOW_CRASH = "com.nevkythera.neva.EXTRA_SHOW_CRASH"

    private const val CRASH_DIR = "crash"
    private const val REPORT_FILE = "crash_report.txt"

    private val handling = AtomicBoolean(false)

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var crashActivityRunning = false

    @Volatile
    private var crashProcess = false

    fun install(app: Application) {
        appContext = app.applicationContext
        crashProcess = isCrashProcess(app.applicationContext)
        Thread.setDefaultUncaughtExceptionHandler(this)
    }

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        if (!handling.compareAndSet(false, true)) {
            killProcess()
            return
        }
        try {
            val ctx = appContext
            if (ctx != null) {
                runCatching { writeReport(ctx, buildReport(ctx, thread, throwable)) }
                if (!crashProcess && !crashActivityRunning) {
                    runCatching { launchCrashActivity(ctx) }
                }
            }
        } catch (_: Throwable) {
        } finally {
            killProcess()
        }
    }

    fun hasReport(context: Context): Boolean = runCatching { reportFile(context).exists() }.getOrDefault(false)

    fun readReport(context: Context): String? = runCatching {
        val f = reportFile(context)
        if (f.exists()) f.readText() else null
    }.getOrDefault(null)

    fun clearReport(context: Context) {
        runCatching { reportFile(context).delete() }
    }

    fun markCrashActivityRunning() {
        crashActivityRunning = true
    }

    fun markCrashActivityStopped() {
        crashActivityRunning = false
    }

    fun launchCrashActivity(context: Context) {
        val intent = Intent(context, CrashActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_SHOW_CRASH, true)
        }
        context.startActivity(intent)
    }

    private fun isCrashProcess(context: Context): Boolean {
        val fromProc = runCatching {
            File("/proc/self/cmdline").readBytes().toString(Charsets.UTF_8)
                .substringBefore('\u0000').trim()
        }.getOrDefault("")
        if (fromProc.isNotEmpty()) return fromProc.endsWith(":crash")
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val pid = Process.myPid()
            am?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
                ?.endsWith(":crash") == true
        }.getOrDefault(false)
    }

    private fun reportFile(context: Context): File = File(File(context.filesDir, CRASH_DIR), REPORT_FILE)

    private fun writeReport(context: Context, report: String) {
        val dir = File(context.filesDir, CRASH_DIR)
        if (!dir.exists()) dir.mkdirs()
        reportFile(context).writeText(report)
    }

    private fun buildReport(context: Context, thread: Thread, throwable: Throwable): String {
        val sw = StringWriter()
        PrintWriter(sw).use { pw ->
            val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            val version = runCatching {
                val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pi.longVersionCode
                } else {
                    @Suppress("DEPRECATION") pi.versionCode.toLong()
                }
                "${pi.versionName} ($code)"
            }.getOrDefault("unknown")
            pw.println("Neva 崩溃报告")
            pw.println("时间：$time")
            pw.println("版本：$version")
            pw.println("设备：${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            pw.println("线程：${thread.name}")
            pw.println("────────────────────────")
            throwable.printStackTrace(pw)
        }
        return sw.toString()
    }

    private fun killProcess() {
        Process.killProcess(Process.myPid())
        exitProcess(1)
    }
}
