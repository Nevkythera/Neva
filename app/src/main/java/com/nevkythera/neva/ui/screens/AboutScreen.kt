/**
 * About screen with version info, update check/download/install, and repository link.
 */

package com.nevkythera.neva.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.LocalSquareShape
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.SquareEdgeButton
import com.nevkythera.neva.util.ApkInstaller
import com.nevkythera.neva.util.AppUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.nevkythera.neva.ui.components.PressableButton

private const val REPOSITORY_URL = "https://github.com/${AppUpdater.REPOSITORY}"

private val ROUND_TOP_PADDING = 36.dp
private val ROUND_BOTTOM_PADDING = 52.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AboutScreen(
    listState: ScalingLazyListState,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isSquare = LocalSquareShape.current

    // scrollToInitialItem centers index 1 by default; bring the first item to center on entry.
    LaunchedEffect(Unit) {
        listState.scrollToItem(0)
    }

    var updateVisible by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<AppUpdater.Release?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var downloadBytes by remember { mutableLongStateOf(0L) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var updateJob by remember { mutableStateOf<Job?>(null) }

    val versionName = remember { AppUpdater.versionName(context) }

    fun checkUpdate() {
        updateJob?.cancel()
        updateJob = scope.launch {
            checking = true
            release = null
            downloadedFile = null
            updateError = null
            downloadBytes = 0L
            try {
                val r = withContext(Dispatchers.IO) { AppUpdater.latest(versionName) }
                release = r
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateError = e.message ?: "检测更新失败"
            } finally {
                checking = false
            }
        }
    }

    fun downloadUpdate() {
        val r = release ?: return
        updateJob?.cancel()
        updateJob = scope.launch {
            downloading = true
            updateError = null
            downloadBytes = 0L
            try {
                val target = AppUpdater.updateApkFile(context)
                val file = withContext(Dispatchers.IO) {
                    val ctx = currentCoroutineContext()
                    AppUpdater.download(r, target, { downloadBytes = it }) { ctx.ensureActive() }
                }
                downloadedFile = file
                downloading = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                downloading = false
                updateError = e.message ?: "下载失败"
            }
        }
    }

    fun installUpdate(file: File) {
        try {
            if (!ApkInstaller.canInstall(context)) {
                updateError = "请先允许安装未知应用，再点对钩继续安装"
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                return
            }
            val manager = context.packageManager
            @Suppress("DEPRECATION")
            val flags = if (Build.VERSION.SDK_INT >= 28) {
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                android.content.pm.PackageManager.GET_SIGNATURES
            }
            @Suppress("DEPRECATION")
            val archive = manager.getPackageArchiveInfo(file.absolutePath, flags) ?: error("无法解析安装包")
            @Suppress("DEPRECATION")
            val current = manager.getPackageInfo(context.packageName, flags)
            check(archive.packageName == context.packageName) { "更新包包名不匹配" }
            val archiveVersion = if (Build.VERSION.SDK_INT >= 28) {
                archive.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                archive.versionCode.toLong()
            }
            check(archiveVersion > AppUpdater.versionCode(context)) { "更新包版本不高于当前版本" }
            @Suppress("DEPRECATION")
            val expected = if (Build.VERSION.SDK_INT >= 28) current.signingInfo?.apkContentsSigners else current.signatures
            @Suppress("DEPRECATION")
            val actual = if (Build.VERSION.SDK_INT >= 28) archive.signingInfo?.apkContentsSigners else archive.signatures
            check(expected != null && actual != null && expected.toSet() == actual.toSet()) { "更新包签名与当前版本不一致" }
            val ok = ApkInstaller.installViaIntent(context, file, "${context.packageName}.fileprovider")
            updateError = if (ok) "已打开系统安装界面，请确认安装" else "此手表无法打开安装器，安装包已保存在应用内"
        } catch (e: Exception) {
            updateError = e.message ?: "安装失败"
        }
    }

    AppScaffold(timeText = { ShapeAwareTimeText() }) {
        ScreenScaffold(
            scrollState = listState,
            scrollIndicator = { ShapeAwareScrollIndicator(listState) },
            edgeButton = {
                SquareEdgeButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("返回", maxLines = 1)
                }
            },
        ) {
            ShapeAwareScalingLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = if (isSquare) {
                    PaddingValues(top = 20.dp, bottom = 20.dp)
                } else {
                    // Round bezel: keep the first/last item clear of the curved edges.
                    PaddingValues(top = ROUND_TOP_PADDING, bottom = ROUND_BOTTOM_PADDING)
                },
            ) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Neva", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text(versionName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Normal)
                        Text(
                            Build.MODEL,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                item {
                    PressableButton(
                        onClick = { updateVisible = true; checkUpdate() },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("检查更新", maxLines = 1)
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 13.dp, vertical = 12.dp),
                    ) {
                        Text("应用介绍", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Neva 是一款使用 Wear Compose 制作的「小趣空间」第三方客户端，专为 Wear OS 智能手表设计。" +
                                "你可以在手表上浏览校园社区、查看帖子与评论、关注感兴趣的创作者，一切尽在腕间。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("本项目采用 AGPL-3.0 开源协议。", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        Text("项目地址", style = MaterialTheme.typography.labelSmall)
                        Text(
                            REPOSITORY_URL,
                            modifier = Modifier.combinedClickable(
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(REPOSITORY_URL))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    } catch (_: Exception) {
                                        copyText(context, REPOSITORY_URL)
                                    }
                                },
                                onLongClick = { copyText(context, REPOSITORY_URL) },
                                onLongClickLabel = "复制文字",
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                        )
                    }
                }

                item { ListHeader { Text("开发者") } }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Nevkythera", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text("Neva 由 Nevkythera 开发维护，是「小趣空间」的非官方第三方客户端。", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    UpdateDialog(
        visible = updateVisible,
        checking = checking,
        release = release,
        downloading = downloading,
        downloadFraction = if (downloadedFile != null) 1f else {
            (downloadBytes.toDouble() / (release?.size ?: 0).coerceAtLeast(1)).toFloat().coerceIn(0f, 1f)
        },
        versionName = versionName,
        error = updateError,
        onConfirm = {
            when {
                checking || downloading -> Unit
                downloadedFile != null -> installUpdate(downloadedFile!!)
                release != null -> downloadUpdate()
                updateError != null -> checkUpdate()
                else -> updateVisible = false
            }
        },
        onDismiss = {
            if (!checking && !downloading) {
                updateJob?.cancel()
                updateVisible = false
            }
        },
    )
}

@Composable
private fun UpdateDialog(
    visible: Boolean,
    checking: Boolean,
    release: AppUpdater.Release?,
    downloading: Boolean,
    downloadFraction: Float,
    versionName: String,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        visible = visible,
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = onDismiss,
        title = {
            DialogScaledDensity {
                OpaqueDialogWindow()
                Text(
                    when {
                        checking || error != null -> "检测更新"
                        release != null -> "新版本 ${release.version}"
                        else -> "当前版本 $versionName"
                    },
                )
            }
        },
        content = {
            item {
                DialogScaledDensity {
                    Text(
                        release?.notes
                            ?: when {
                                checking -> "正在连接更新源…"
                                error == null -> "已经是最新版本"
                                else -> "请检查网络后重试"
                            },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (downloading || checking || release != null) {
                item {
                    DialogScaledDensity {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (checking) {
                                CircularProgressIndicator()
                            } else if (downloading) {
                                CircularProgressIndicator(progress = { downloadFraction })
                                Spacer(Modifier.height(4.dp))
                                Text("正在下载 ${(downloadFraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            if (error != null) {
                item {
                    DialogScaledDensity {
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            DialogScaledDensity {
                AlertDialogDefaults.ConfirmButton(onClick = onConfirm)
            }
        },
        dismissButton = {
            DialogScaledDensity {
                AlertDialogDefaults.DismissButton(onClick = onDismiss)
            }
        },
    )
}

private fun copyText(context: Context, text: String) {
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Neva", text))
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
    }
}
