@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

/**
 * App detail screen: loads detail/comments, posts comments, and handles download/install.
 */

package com.nevkythera.neva.ui.screens

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.PlaceholderDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.api.AppComment
import com.nevkythera.neva.api.AppDetail
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.data.SessionStore
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.ImageViewerDialog
import com.nevkythera.neva.ui.components.MorphingRingIndicator
import com.nevkythera.neva.ui.components.NetworkAvatar
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.SquareEdgeButton
import com.nevkythera.neva.ui.components.nevaShimmer
import com.nevkythera.neva.util.DownloadBus
import com.nevkythera.neva.util.DownloadLinkResolver
import com.nevkythera.neva.util.InstallResultBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.nevkythera.neva.ui.components.PressableButton

private data class ResolvedDownload(
    val url: String,
    val name: String,
    val size: String?,
    val originalUrl: String,
)

@Composable
fun AppDetailScreen(
    appsId: Long,
    appsVersionId: Long,
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var detail by remember { mutableStateOf<AppDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var comments by remember { mutableStateOf<List<AppComment>>(emptyList()) }
    var commentPage by remember { mutableIntStateOf(1) }
    var commentTotalPages by remember { mutableIntStateOf(1) }
    var commentsLoading by remember { mutableStateOf(false) }
    var showWriteComment by remember { mutableStateOf(false) }
    var commentDraft by remember { mutableStateOf("") }
    var sendingComment by remember { mutableStateOf(false) }

    var downloadProgress by remember { mutableIntStateOf(-1) }
    var installHint by remember { mutableStateOf<String?>(null) }
    var resolvingLink by remember { mutableStateOf(false) }
    var resolvedDownload by remember { mutableStateOf<ResolvedDownload?>(null) }

    var previewUrl by remember { mutableStateOf<String?>(null) }

    fun loadDetail() {
        loading = true
        loadError = null
        scope.launch {
            val token = sessionStore.token.orEmpty()
            val resp = XiaoQuApi.ApiServiceImpl.getAppsInformation(
                token = token, appsId = appsId, appsVersionId = appsVersionId,
            ).getOrNull()
            if (resp != null && resp.code == 1) {
                detail = resp.data
            } else {
                loadError = resp?.msg?.takeIf { it.isNotBlank() }?.let { "加载失败：$it" }
                    ?: "加载失败，请检查网络"
            }
            loading = false
        }
    }

    fun loadComments(page: Int) {
        if (commentsLoading) return
        commentsLoading = true
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.getAppsCommentList(
                appsId = appsId, appsVersionId = appsVersionId,
                limit = COMMENT_PAGE_SIZE, page = page,
            ).getOrNull()
            if (resp != null && resp.code == 1) {
                comments = comments + resp.data.list
                commentPage = page
                commentTotalPages = resp.data.pagecount.coerceAtLeast(1)
            }
            commentsLoading = false
        }
    }

    fun submitComment() {
        if (sendingComment) return
        val token = sessionStore.token
        if (token == null) {
            Toast.makeText(context, "未登录，请先登录", Toast.LENGTH_SHORT).show()
            return
        }
        val content = commentDraft.trim()
        if (content.isEmpty()) {
            Toast.makeText(context, "评论内容不能为空", Toast.LENGTH_SHORT).show()
            return
        }
        sendingComment = true
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.postAppComment(
                token = token, content = content, appsId = appsId, appsVersionId = appsVersionId,
            ).getOrNull()
            sendingComment = false
            if (resp != null && resp.code == 1) {
                commentDraft = ""
                showWriteComment = false
                Toast.makeText(context, "评论成功", Toast.LENGTH_SHORT).show()
                comments = emptyList()
                commentPage = 1
                commentTotalPages = 1
                loadComments(1)
            } else {
                Toast.makeText(
                    context,
                    resp?.msg?.takeIf { it.isNotBlank() }?.let { "评论失败：$it" } ?: "评论失败，请检查网络",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun installDirectApk(downloadUrl: String, app: AppDetail) {
        DownloadBus.start(
            context = context,
            url = downloadUrl,
            appName = app.appname,
            appsId = appsId,
            versionId = appsVersionId,
            sizeText = app.app_size,
        )
        downloadProgress = -1
    }

    fun downloadAndInstall(app: AppDetail) {
        if (downloadProgress >= 0 || resolvingLink) return
        val url = app.download
        if (DownloadLinkResolver.classify(url) == DownloadLinkResolver.Kind.Empty) {
            Toast.makeText(context, "该应用没有下载地址", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            if (app.is_pay == 1 && !app.is_user_pay) {
                val token = sessionStore.token
                if (token == null) {
                    Toast.makeText(context, "购买需要先登录", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val payResp = XiaoQuApi.ApiServiceImpl.payForApp(
                    token = token, appsId = appsId, appsVersionId = appsVersionId, money = app.pay_money,
                ).getOrNull()
                if (payResp == null || payResp.code != 1) {
                    Toast.makeText(context, payResp?.msg ?: "购买失败", Toast.LENGTH_SHORT).show()
                    return@launch
                }
            }

            XiaoQuApi.ApiServiceImpl.addDownloadCount(appsId = appsId)
            val downloadUrl = url!!
            when (DownloadLinkResolver.classify(downloadUrl)) {
                DownloadLinkResolver.Kind.DirectApk -> installDirectApk(downloadUrl, app)
                DownloadLinkResolver.Kind.Lanzou -> {
                    resolvingLink = true
                    val pwd = DownloadLinkResolver.lanzouPwd(app.app_introduce, app.app_explain, app.appname)
                    val resp = XiaoQuApi.resolveLanzouLink(downloadUrl, pwd).getOrNull()
                    resolvingLink = false
                    val direct = resp?.directUrl()
                    if (!direct.isNullOrBlank()) {
                        resolvedDownload = ResolvedDownload(
                            url = direct,
                            name = resp.data?.filename?.takeUnless { it.isNullOrBlank() } ?: app.appname,
                            size = resp.data?.filesize,
                            originalUrl = downloadUrl,
                        )
                    } else {
                        Toast.makeText(context, "解析失败，已切换为原链接", Toast.LENGTH_SHORT).show()
                        DownloadLinkResolver.openInBrowser(context, downloadUrl)
                    }
                }
                DownloadLinkResolver.Kind.WebPage -> DownloadLinkResolver.openInBrowser(context, downloadUrl)
                DownloadLinkResolver.Kind.Empty -> Unit
            }
        }
    }

    LaunchedEffect(Unit) {
        loadDetail()
        loadComments(1)
    }

    LaunchedEffect(Unit) {
        InstallResultBus.setListener { success, message ->
            downloadProgress = -1
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
        try {
            kotlinx.coroutines.awaitCancellation()
        } finally {
            InstallResultBus.setListener(null)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AppScaffold(timeText = { ShapeAwareTimeText() }) {
            ScreenScaffold(
                scrollState = listState,
                scrollIndicator = { ShapeAwareScrollIndicator(listState) },
            ) {
                ShapeAwareScalingLazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { ListHeader { Text("应用详情") } }

                    when {
                        loadError != null -> {
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(loadError ?: "", color = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.height(4.dp))
                                    PressableButton(onClick = { loadDetail() }) { Text("重试") }
                                }
                            }
                        }
                        loading || detail == null -> {
                            items(items = listOf(0, 1, 2), key = { it }) { LoadingPlaceholderCard() }
                        }
                        else -> {
                            val app = detail!!
                            item { AppHeaderCard(app = app) }
                            item {
                                val linkKind = DownloadLinkResolver.classify(app.download)
                                val buttonText = when {
                                    resolvingLink -> "解析中…"
                                    downloadProgress in 0..100 -> "下载中 ${downloadProgress}%"
                                    downloadProgress == 101 -> "安装中…"
                                    app.is_pay == 1 && !app.is_user_pay -> "购买并下载 (${app.pay_money}币)"
                                    linkKind == DownloadLinkResolver.Kind.WebPage -> "浏览器打开"
                                    linkKind == DownloadLinkResolver.Kind.Lanzou -> "解析下载"
                                    else -> "下载安装"
                                }
                                PressableButton(
                                    onClick = { downloadAndInstall(app) },
                                    enabled = downloadProgress < 0 && !resolvingLink,
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(buttonText)
                                }
                            }
                            if (!app.app_explain.isNullOrBlank()) {
                                item { InfoCard(title = "更新日志", body = app.app_explain) }
                            }
                            if (!app.app_introduce.isNullOrBlank()) {
                                item {
                                    Card(onClick = {}) {
                                        Column {
                                            Text("应用介绍", style = MaterialTheme.typography.titleSmall)
                                            Spacer(Modifier.height(4.dp))
                                            LinkifiedText(
                                                text = app.app_introduce,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                ),
                                                onLinkClick = { /* Detail links are opened by the system */ },
                                            )
                                        }
                                    }
                                }
                            }
                            val shots = app.app_introduction_image_array.orEmpty().filter { it.isNotBlank() }
                            if (shots.isNotEmpty()) {
                                item { Text("应用截图", style = MaterialTheme.typography.labelMedium) }
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        shots.forEach { url ->
                                            AppShotThumbnail(url = url) { previewUrl = it }
                                        }
                                    }
                                }
                            }
                            item {
                                PressableButton(onClick = { showWriteComment = true }) { Text("写评论") }
                            }
                            item {
                                ListHeader { Text("评论 (${app.comment_count})") }
                            }
                            if (comments.isEmpty() && !commentsLoading) {
                                item { Text("暂无评论", textAlign = TextAlign.Center) }
                            } else {
                                items(items = comments, key = { it.id }) { c ->
                                    AppCommentCard(comment = c, onClick = {})
                                }
                                if (commentPage < commentTotalPages) {
                                    item {
                                        PressableButton(onClick = { loadComments(commentPage + 1) }) { Text("加载更多评论") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        resolvedDownload?.let { resolved ->
            androidx.wear.compose.material3.AlertDialog(
                visible = true,
                properties = DialogProperties(decorFitsSystemWindows = false),
                onDismissRequest = { resolvedDownload = null },
                edgeButton = {
                    DialogScaledDensity {
                        SquareEdgeButton(onClick = {
                            resolvedDownload = null
                            detail?.let { installDirectApk(resolved.url, it) }
                        }) { Text("下载") }
                    }
                },
                title = {
                    DialogScaledDensity {
                        OpaqueDialogWindow()
                        Text("下载已就绪")
                    }
                },
                content = {
                    item {
                        DialogScaledDensity {
                            Text(resolved.name, style = MaterialTheme.typography.bodySmall)
                            if (!resolved.size.isNullOrBlank()) {
                                Text("大小 ${resolved.size}", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("直链有时效，请尽快下载", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        DialogScaledDensity {
                            PressableButton(
                                onClick = {
                                    resolvedDownload = null
                                    DownloadLinkResolver.openInBrowser(context, resolved.originalUrl)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("打开原链接") }
                        }
                    }
                },
            )
        }

        if (resolvingLink) {
            androidx.wear.compose.material3.AlertDialog(
                visible = true,
                properties = DialogProperties(decorFitsSystemWindows = false),
                onDismissRequest = { resolvingLink = false },
                title = {
                    DialogScaledDensity {
                        OpaqueDialogWindow()
                        Text("解析下载链接")
                    }
                },
                content = {
                    item {
                        DialogScaledDensity {
                            MorphingRingIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                diameter = 40.dp,
                            )
                        }
                    }
                },
            )
        }

        installHint?.let { hint ->
            androidx.wear.compose.material3.AlertDialog(
                visible = true,
                properties = DialogProperties(decorFitsSystemWindows = false),
                onDismissRequest = { installHint = null },
                edgeButton = {
                    DialogScaledDensity {
                        SquareEdgeButton(onClick = { installHint = null }) { Text("知道了") }
                    }
                },
                title = {
                    DialogScaledDensity {
                        OpaqueDialogWindow()
                        Text("安装提示")
                    }
                },
                content = {
                    item {
                        DialogScaledDensity {
                            Text(hint, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
            )
        }

        if (showWriteComment) {
            androidx.wear.compose.material3.AlertDialog(
                visible = true,
                properties = DialogProperties(decorFitsSystemWindows = false),
                onDismissRequest = { showWriteComment = false },
                edgeButton = {
                    DialogScaledDensity {
                        SquareEdgeButton(onClick = { submitComment() }) { Text("发送") }
                    }
                },
                title = {
                    DialogScaledDensity {
                        OpaqueDialogWindow()
                        Text("写评论")
                    }
                },
                content = {
                    item {
                        DialogScaledDensity {
                            CommentInputField(
                                value = commentDraft,
                                onValueChange = { commentDraft = it },
                                enabled = !sendingComment,
                            )
                        }
                    }
                },
            )
        }

        ImageViewerDialog(
            visible = previewUrl != null,
            imageUrl = previewUrl,
            onDismiss = { previewUrl = null },
        )

        if (loading && detail == null && loadError == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .nevaShimmer(shape = RectangleShape),
                contentAlignment = Alignment.Center,
            ) {
                MorphingRingIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    diameter = 48.dp,
                )
            }
        }
    }
}

@Composable
private fun AppHeaderCard(app: AppDetail) {
    Card(onClick = {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NetworkAvatar(
                url = app.app_icon,
                modifier = Modifier.size(48.dp),
                contentDescription = "应用图标",
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(app.appname, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text("v${app.version} · ${app.app_size}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${app.download_count}次下载 · ${app.category_name}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("开发者：${app.nickname.ifBlank { app.username }}", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(onClick = {}) {
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AppCommentCard(comment: AppComment, onClick: () -> Unit) {
    Card(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NetworkAvatar(url = comment.usertx, modifier = Modifier.size(28.dp), contentDescription = "头像")
            Spacer(Modifier.width(8.dp))
            Text(
                comment.nickname.ifBlank { comment.username },
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.basicMarquee(),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(comment.content, style = MaterialTheme.typography.bodySmall)
        if (!comment.parentcontent.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("回复 @${comment.parentnickname.orEmpty()}：${comment.parentcontent}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Text(comment.time, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun AppShotThumbnail(url: String, onImageClick: (String) -> Unit) {
    var bitmap by remember(url) { mutableStateOf<android.graphics.Bitmap?>(null) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(url) {
        val bmp = withContext(Dispatchers.IO) {
            XiaoQuApi.downloadImage(url).getOrNull()?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }
        if (bmp != null) {
            bitmap = bmp
            alpha.animateTo(1f, animationSpec = tween(200))
        }
    }
    val baseModifier = Modifier
        .size(88.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer)
    val currentBitmap = bitmap
    val shimmerModifier = if (currentBitmap == null) baseModifier.nevaShimmer(shape = RoundedCornerShape(12.dp)) else baseModifier
    Box(modifier = shimmerModifier.clickable { onImageClick(url) }, contentAlignment = Alignment.Center) {
        if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = "应用截图",
                modifier = Modifier.fillMaxSize().alpha(alpha.value),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(Modifier.fillMaxSize().background(PlaceholderDefaults.color))
        }
    }
}

private const val COMMENT_PAGE_SIZE = 10
