/**
 * Global download session shared by the app detail screen and the full-screen progress page.
 * The app-scoped coroutine keeps the transfer alive while navigating between screens.
 */

package com.nevkythera.neva.util

import android.content.Context
import com.nevkythera.neva.api.XiaoQuApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object DownloadBus {

    sealed interface Phase {
        data object Idle : Phase
        data object Downloading : Phase
        data object Installing : Phase
        data object Done : Phase
        data class Failed(val message: String) : Phase
    }

    data class State(
        val phase: Phase = Phase.Idle,
        val progress: Int = 0,
        val appName: String = "",
        val appsId: Long = 0L,
        val versionId: Long = 0L,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    var onNavigateToProgress: (() -> Unit)? = null

    fun start(
        context: Context,
        url: String,
        appName: String,
        appsId: Long,
        versionId: Long,
        sizeText: String = "",
    ) {
        _state.value = State(phase = Phase.Downloading, appName = appName, appsId = appsId, versionId = versionId)
        onNavigateToProgress?.invoke()

        scope.launch {
            if (!ApkInstaller.canInstall(context)) {
                fail("需要授权「安装未知应用」权限")
                ApkInstaller.requestInstallPermission(context)
                return@launch
            }
            val dest = ApkInstaller.apkCacheFile(context, appsId, versionId)
            val result = XiaoQuApi.downloadApp(
                url = url,
                dest = dest,
                onProgress = { pct -> _state.value = _state.value.copy(progress = pct) },
                knownSize = parseSize(sizeText),
            )
            result.fold(
                onSuccess = { file ->
                    _state.value = _state.value.copy(phase = Phase.Installing, progress = 100)
                    val ok = ApkInstaller.install(context, file, appName)
                    if (ok) {
                        _state.value = _state.value.copy(phase = Phase.Done)
                    } else {
                        fail("安装准备失败，请重试")
                    }
                },
                onFailure = { error ->
                    fail(error.message ?: "下载失败")
                },
            )
        }
    }

    fun reset() {
        _state.value = State()
    }

    private fun fail(message: String) {
        _state.value = _state.value.copy(phase = Phase.Failed(message))
    }

    private fun parseSize(text: String): Long {
        val match = Regex("([0-9.]+)\\s*([KMGT]?)B?", RegexOption.IGNORE_CASE)
            .find(text) ?: return -1L
        val value = match.groupValues[1].toDoubleOrNull() ?: return -1L
        val multiplier = when (match.groupValues[2].uppercase()) {
            "K" -> 1024L
            "M" -> 1024L * 1024L
            "G" -> 1024L * 1024L * 1024L
            "T" -> 1024L * 1024L * 1024L * 1024L
            else -> 1L
        }
        val bytes = (value * multiplier).toLong()
        return if (bytes > 0) bytes else -1L
    }
}
