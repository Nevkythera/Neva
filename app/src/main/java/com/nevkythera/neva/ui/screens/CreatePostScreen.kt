@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

/**
 * Create-post screen with in-app image selection, sequential image upload, and publishing.
 */

package com.nevkythera.neva.ui.screens

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Send
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.data.SessionStore
import com.nevkythera.neva.ui.components.AlbumPickerDialog
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.ImageViewerDialog
import com.nevkythera.neva.ui.components.InputCard
import com.nevkythera.neva.ui.components.MorphingRingIndicator
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.readAlbumImageBytes
import com.nevkythera.neva.ui.components.rememberAlbumBitmap
import kotlinx.coroutines.launch
import com.nevkythera.neva.ui.components.PressableButton

@Composable
fun CreatePostScreen(
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
    onLoginClick: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var sectionIndex by remember { mutableIntStateOf(0) }
    var publishing by remember { mutableStateOf(false) }
    var published by remember { mutableStateOf(false) }
    var resultMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val loggedIn = sessionStore.isLoggedIn

    val candidateIds = remember { mutableStateListOf<Long>() }
    var showPicker by remember { mutableStateOf(false) }
    var previewId by remember { mutableStateOf<Long?>(null) }
    var uploadStage by remember { mutableStateOf("") }

    fun doPublish() {
        if (publishing || published) return
        val t = title.trim()
        val c = content.trim()
        when {
            t.isEmpty() -> { resultMsg = "请输入标题"; return }
            c.isEmpty() -> { resultMsg = "请输入正文"; return }
        }
        val token = sessionStore.token
        if (token == null) { resultMsg = "请先登录"; return }
        publishing = true
        resultMsg = null
        uploadStage = "正在上传图片…"
        scope.launch {
            val urls = mutableListOf<String>()
            for (id in candidateIds.toList()) {
                val bytes = readAlbumImageBytes(context, id)
                if (bytes == null) {
                    publishing = false
                    resultMsg = "读取图片失败，请重试"
                    return@launch
                }
                val uploaded = XiaoQuApi.uploadImageToBed(bytes, "post_${id}.jpg").getOrNull()
                if (uploaded == null) {
                    publishing = false
                    resultMsg = "图片上传失败，请检查网络"
                    return@launch
                }
                urls.add(uploaded)
            }

            uploadStage = "正在发布…"
            val resp = XiaoQuApi.ApiServiceImpl.createPost(
                token = token,
                title = t,
                content = c,
                sectionId = POST_SECTIONS[sectionIndex].id,
                imageUrls = urls.joinToString(",").ifBlank { null },
            ).getOrNull()
            publishing = false
            if (resp != null && resp.code == 1) {
                published = true
            } else {
                resultMsg = resp?.msg?.takeIf { it.isNotBlank() }?.let { "发布失败：$it" }
                    ?: "发布失败，请检查网络"
            }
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
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { ListHeader { Text(if (published) "发布成功" else "发布帖子") } }

                    when {
                        published -> {
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "成功",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text("帖子发布成功", textAlign = TextAlign.Center)
                                    Spacer(Modifier.height(8.dp))
                                    PressableButton(onClick = onBack) { Text("完成") }
                                }
                            }
                        }

                        !loggedIn -> {
                            item { Text("请先登录后再发布帖子", textAlign = TextAlign.Center) }
                            item { PressableButton(onClick = onLoginClick) { Text("去登录") } }
                        }

                        else -> {
                            item {
                                InputCard(
                                    value = title,
                                    onValueChange = { title = it; resultMsg = null },
                                    placeholder = "标题",
                                )
                            }
                            item {
                                CommentInputField(
                                    value = content,
                                    onValueChange = { content = it; resultMsg = null },
                                    placeholder = "写下帖子正文…",
                                    modifier = Modifier.fillMaxWidth().height(150.dp),
                                )
                            }
                            item {
                                PressableButton(onClick = { sectionIndex = (sectionIndex + 1) % POST_SECTIONS.size }) {
                                    Text("板块：${POST_SECTIONS[sectionIndex].name} · 点击切换")
                                }
                            }

                            item {
                                ImageCandidateRow(
                                    context = context,
                                    candidateIds = candidateIds,
                                    onAddClick = { showPicker = true },
                                    onPreview = { previewId = it },
                                    onRemove = { candidateIds.remove(it) },
                                )
                            }

                            resultMsg?.let { msg ->
                                item {
                                    Text(
                                        text = msg,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            item {
                                PressableButton(
                                    onClick = { doPublish() },
                                    enabled = !publishing,
                                ) {
                                    Icon(Icons.Rounded.Send, contentDescription = "发布")
                                    Spacer(Modifier.size(6.dp))
                                    Text(if (publishing) "处理中…" else "发布")
                                }
                            }
                        }
                    }
                }
            }
        }

        AlbumPickerDialog(
            visible = showPicker,
            maxCount = MAX_CANDIDATE_IMAGES,
            selectedIds = candidateIds.toList(),
            onConfirm = { ids ->
                candidateIds.clear()
                candidateIds.addAll(ids)
                showPicker = false
            },
            onPreview = { previewId = it },
            onDismiss = { showPicker = false },
        )

        ImageViewerDialog(
            visible = previewId != null,
            imageUrl = null,
            localImageId = previewId,
            onDismiss = { previewId = null },
        )

        if (publishing) {
            UploadProgressDialog(stage = uploadStage)
        }
    }
}

@Composable
private fun ImageCandidateRow(
    context: Context,
    candidateIds: List<Long>,
    onAddClick: () -> Unit,
    onPreview: (Long) -> Unit,
    onRemove: (Long) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "图片（${candidateIds.size}/$MAX_CANDIDATE_IMAGES）· 顺序即发布顺序",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Card(
                onClick = onAddClick,
                enabled = candidateIds.size < MAX_CANDIDATE_IMAGES,
                shape = RoundedCornerShape(CARD_CORNER),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(width = CARD_WIDTH, height = CARD_HEIGHT),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加图片")
                        Spacer(Modifier.size(4.dp))
                        Text("添加", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            candidateIds.forEach { id ->
                CandidateCard(
                    context = context,
                    imageId = id,
                    onPreview = { onPreview(id) },
                    onRemove = { onRemove(id) },
                )
            }
        }
    }
}

@Composable
private fun CandidateCard(
    context: Context,
    imageId: Long,
    onPreview: () -> Unit,
    onRemove: () -> Unit,
) {
    val bitmap = rememberAlbumBitmap(context, imageId, THUMB_SIZE_PX)
    Card(
        onClick = onPreview,
        shape = RoundedCornerShape(CARD_CORNER),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(width = CARD_WIDTH, height = CARD_HEIGHT),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IMAGE_HEIGHT)
                .clip(RoundedCornerShape(topStart = CARD_CORNER, topEnd = CARD_CORNER)),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "候选图片",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(DELETE_BAR_HEIGHT)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "删除图片")
        }
    }
}

@Composable
private fun UploadProgressDialog(stage: String) {
    AlertDialog(
        visible = true,
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = {},
        title = {
            DialogScaledDensity {
                OpaqueDialogWindow()
                Text(stage)
            }
        },
        content = {
            item {
                DialogScaledDensity {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MorphingRingIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            diameter = 48.dp,
                        )
                    }
                }
            }
        },
    )
}

private data class PostSection(val id: Int, val name: String)

private val POST_SECTIONS = listOf(
    PostSection(1, "校园广场"),
    PostSection(2, "学习交流"),
    PostSection(3, "生活日常"),
    PostSection(4, "问答求助"),
    PostSection(5, "资源分享"),
    PostSection(6, "闲聊灌水"),
)

private const val MAX_CANDIDATE_IMAGES = 20

private val CARD_WIDTH = 72.dp
private val IMAGE_HEIGHT = 72.dp
private val DELETE_BAR_HEIGHT = 26.dp
private val CARD_HEIGHT = IMAGE_HEIGHT + DELETE_BAR_HEIGHT
private val CARD_CORNER = 13.dp
private const val THUMB_SIZE_PX = 160
