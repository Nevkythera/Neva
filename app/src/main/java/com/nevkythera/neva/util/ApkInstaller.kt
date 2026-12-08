/**
 * APK installer using PackageInstaller sessions, with a FileProvider/Intent fallback.
 */

package com.nevkythera.neva.util

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File

object ApkInstaller {
    private const val TAG = "ApkInstaller"

    const val ACTION_INSTALL_COMPLETE = "com.nevkythera.neva.ACTION_INSTALL_COMMIT"
    const val EXTRA_APP_LABEL = "app_label"

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun requestInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val intent = Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES")
                .setData(Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun install(context: Context, apkFile: File, appLabel: String = ""): Boolean {
        val installer = context.packageManager.packageInstaller
        var session: PackageInstaller.Session? = null
        return try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = installer.createSession(params)
            session = installer.openSession(sessionId)

            val out = session.openWrite("package_app", 0, -1)
            try {
                apkFile.inputStream().use { input -> input.copyTo(out) }
                session.fsync(out)
            } finally {
                out.close()
            }

            val callback = Intent(ACTION_INSTALL_COMPLETE).setPackage(context.packageName)
            callback.putExtra(EXTRA_APP_LABEL, appLabel)
            val flags =
                if (Build.VERSION.SDK_INT < 31) {
                    PendingIntent.FLAG_UPDATE_CURRENT
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                }
            session.commit(PendingIntent.getBroadcast(context, sessionId, callback, flags).intentSender)
            Log.d(TAG, "Install session committed: $sessionId")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Install failed: ${e.message}")
            session?.abandon()
            false
        } finally {
            session?.close()
        }
    }

    fun installViaIntent(context: Context, apkFile: File, authority: String): Boolean {
        return try {
            val uri: Uri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) == null) {
                Log.e(TAG, "No activity found to handle APK installation")
                false
            } else {
                context.startActivity(intent)
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "installViaIntent failed: ${e.message}")
            false
        }
    }

    fun apkCacheFile(context: Context, appsId: Long, versionId: Long): File {
        val dir = File(context.cacheDir, "apks").apply { if (!exists()) mkdirs() }
        return File(dir, "app_${appsId}_${versionId}.apk")
    }

    class InstallResultReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_INSTALL_COMPLETE) return
            val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
            val label = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty()
            Log.d(TAG, "Install result: status=$status, message=$message, label=$label")
            when (status) {
                PackageInstaller.STATUS_SUCCESS -> {
                    val confirm: Intent? = if (Build.VERSION.SDK_INT < 33) {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    } else {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    }
                    if (confirm != null && (confirm.component != null || confirm.action != null)) {
                        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            context.startActivity(confirm)
                        } catch (e: Exception) {
                            Log.e(TAG, "start confirm activity failed: ${e.message}")
                        }
                    } else {
                        Log.e(TAG, "Install confirm intent missing")
                    }
                    InstallResultBus.notifyInstallResult(true, "$label 安装成功")
                }
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirm: Intent? = if (Build.VERSION.SDK_INT < 33) {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    } else {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    }
                    if (confirm != null) {
                        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(confirm)
                    }
                }
                else -> {
                    InstallResultBus.notifyInstallResult(false, "安装失败：$message")
                }
            }
        }
    }
}

object InstallResultBus {
    @Volatile
    private var listener: ((Boolean, String) -> Unit)? = null

    fun setListener(listener: ((Boolean, String) -> Unit)?) {
        this.listener = listener
    }

    fun notifyInstallResult(success: Boolean, message: String) {
        listener?.invoke(success, message)
    }
}
