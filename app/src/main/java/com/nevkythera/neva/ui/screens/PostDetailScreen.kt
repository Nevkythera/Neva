@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

/**
 * Post detail screen: comments with relative time, coin/reward, replies, and self-comment deletion.
 */

package com.nevkythera.neva.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import com.nevkythera.neva.ui.components.SquareEdgeButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.PlaceholderDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.nevaShimmer
import com.nevkythera.neva.api.Comment
import com.nevkythera.neva.api.PostDetail
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.data.SessionStore
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.ImageViewerDialog
import com.nevkythera.neva.ui.components.InputCard
import com.nevkythera.neva.ui.components.MorphingRingIndicator
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import kotlinx.coroutines.launch
import com.nevkythera.neva.ui.components.PressableButton

private const val COMMENT_PAGE_SIZE = 5
private const val PREFETCH_REMAINING = COMMENT_PAGE_SIZE + 3
private val COMMENT_PLACEHOLDER_HEIGHT = 104.dp
private val THUMB_SIZE = 88.dp
private val THUMB_CORNER = 12.dp

private fun formatRelativeTime(time: String): String {
    if (time.isBlank()) return ""
    return try {
        val parsed = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            .parse(time)?.time ?: return time
        val minutes = (System.currentTimeMillis() - parsed) / 60_000L
        when {
            minutes < 0 -> time
            minutes < 1 -> "刚刚"
            minutes < 60 -> "${minutes}分钟前"
            minutes < 60 * 24 -> "${minutes / 60}小时前"
            minutes < 60 * 24 * 30 -> "${minutes / (60 * 24)}天前"
            minutes < 60 * 24 * 365 -> "${minutes / (60 * 24 * 30)}个月前"
            else -> "${minutes / (60 * 24 * 365)}年前"
        }
    } catch (_: Exception) {
        time
    }
}

private data class CommentSlot(
    val key: String,
    val comment: Comment? = null,
    val reveal: Boolean = false,
)

@Composable
fun PostDetailScreen(
    postId: Long,
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
    onPostClick: (Long) -> Unit,
    onUserClick: (Long) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var detail by remember { mutableStateOf<PostDetail?>(null) }
    var slots by remember { mutableStateOf<List<CommentSlot>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var isLiked by remember { mutableStateOf(false) }
    var likeCount by remember { mutableIntStateOf(0) }
    var commentCount by remember { mutableIntStateOf(0) }
    var fullText by remember { mutableStateOf<Pair<String, String>?>(null) }
    var previewImage by remember { mutableStateOf<String?>(null) }
    var pendingLink by remember { mutableStateOf<String?>(null) }
    var showWriteComment by remember { mutableStateOf(false) }
    var commentDraft by remember { mutableStateOf("") }
    var sendingComment by remember { mutableStateOf(false) }
    var replyingTo by remember { mutableStateOf<Comment?>(null) }
    var showReward by remember { mutableStateOf(false) }
    var rewardAmount by remember { mutableStateOf("10") }
    var coinBalance by remember { mutableStateOf<Int?>(null) }
    var loadingBalance by remember { mutableStateOf(false) }
    var rewarding by remember { mutableStateOf(false) }
    var rewardResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pendingDeleteComment by remember { mutableStateOf<Comment?>(null) }
    var deletingComment by remember { mutableStateOf(false) }
    val hasMore = currentPage < totalPages

    val spinnerAlpha = remember { Animatable(1f) }
    var spinnerMounted by remember { mutableStateOf(true) }
    LaunchedEffect(loading) {
        if (!loading && spinnerAlpha.value > 0f) {
            spinnerAlpha.animateTo(0f, animationSpec = tween(300))
            spinnerMounted = false
        }
    }

    fun loadDetailAndFirstPage() {
        loading = true
        error = null
        slots = emptyList()
        currentPage = 1
        totalPages = 1
        val token = sessionStore.token
        if (token == null) {
            error = "未登录"
            loading = false
            return
        }
        scope.launch {
            val detailResp = XiaoQuApi.ApiServiceImpl.getPostDetail(token = token, postId = postId).getOrNull()
            if (detailResp == null || detailResp.code != 1) {
                error = when {
                    detailResp == null -> "加载失败，请检查网络"
                    else -> detailResp.msg.ifBlank { "加载失败" }
                }.let { "加载失败：$it" }
                loading = false
                return@launch
            }
            val d = detailResp.data
            detail = d
            isLiked = d.is_thumbs == 1
            likeCount = d.thumbs.toIntOrNull() ?: 0
            commentCount = d.comment.toIntOrNull() ?: 0

            slots = (0 until COMMENT_PAGE_SIZE).map { i ->
                CommentSlot(key = "slot-1-$i")
            }
            loading = false

            val commentsResp = XiaoQuApi.ApiServiceImpl.getPostComments(
                postId = postId, limit = COMMENT_PAGE_SIZE, page = 1,
            ).getOrNull()
            if (commentsResp != null && commentsResp.code == 1) {
                val newList = commentsResp.data.list
                val placeholderKeys = slots.filter { it.comment == null }.map { it.key }
                val filled = newList.mapIndexed { i, c ->
                    CommentSlot(
                        key = placeholderKeys.getOrNull(i) ?: "cmt-${c.id}-${i}",
                        comment = c,
                        reveal = true,
                    )
                }
                slots = slots.filterNot { it.comment == null } + filled
                currentPage = 1
                totalPages = commentsResp.data.pagecount.coerceAtLeast(1)
            } else {
                error = commentsResp?.msg?.takeIf { it.isNotBlank() }?.let { "加载失败：$it" }
                    ?: "加载失败，请检查网络"
                slots = slots.filterNot { it.comment == null }
            }
        }
    }

    fun loadMore(page: Int) {
        if (page == 1) return
        loadingMore = true
        scope.launch {
            val placeholders = (0 until COMMENT_PAGE_SIZE).map { i ->
                CommentSlot(key = "slot-${page}-${i}")
            }
            slots = slots + placeholders
            val resp = XiaoQuApi.ApiServiceImpl.getPostComments(
                postId = postId, limit = COMMENT_PAGE_SIZE, page = page,
            ).getOrNull()
            if (resp != null && resp.code == 1) {
                val newList = resp.data.list
                val placeholderKeys = slots.filter { it.comment == null }.map { it.key }
                val filled = newList.mapIndexed { i, c ->
                    CommentSlot(
                        key = placeholderKeys.getOrNull(i) ?: "cmt-${c.id}-${i}",
                        comment = c,
                        reveal = true,
                    )
                }
                slots = slots.filterNot { it.comment == null } + filled
                currentPage = page
                totalPages = if (newList.isEmpty() && page > 1) page else resp.data.pagecount.coerceAtLeast(1)
            } else {
                error = resp?.msg?.takeIf { it.isNotBlank() }?.let { "加载失败：$it" }
                    ?: "加载失败，请检查网络"
                slots = slots.filterNot { it.comment == null }
            }
            loadingMore = false
        }
    }

    fun toggleLike() {
        val token = sessionStore.token ?: return
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.likePost(token = token, postId = postId).getOrNull()
            if (resp != null && resp.code == 1) {
                isLiked = !isLiked
                likeCount += if (isLiked) 1 else -1
            }
        }
    }

    fun fetchCoinBalance() {
        val token = sessionStore.token
        val userId = sessionStore.userId
        if (token == null || userId <= 0L) {
            coinBalance = null
            return
        }
        loadingBalance = true
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.getUserInformation(
                userId = userId, token = token,
            ).getOrNull()
            coinBalance = if (resp != null && resp.code == 1) resp.data.money else null
            loadingBalance = false
        }
    }

    fun submitReward() {
        if (rewarding) return
        val token = sessionStore.token
        if (token == null) {
            rewardResult = false to "未登录，请先登录"
            return
        }
        val amount = rewardAmount.toIntOrNull()
        if (amount == null || amount <= 0) {
            rewardResult = false to "请输入有效的投币数量"
            return
        }
        if (coinBalance != null && amount > coinBalance!!) {
            rewardResult = false to "硬币余额不足"
            return
        }
        rewarding = true
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.rewardPost(
                token = token, postId = postId, money = amount, payment = 0,
            ).getOrNull()
            rewarding = false
            if (resp != null && resp.code == 1) {
                coinBalance?.let { coinBalance = it - amount }
                rewardResult = true to "投币成功，感谢支持！"
            } else {
                rewardResult = false to (resp?.msg?.takeIf { it.isNotBlank() }?.let { "投币失败：$it" }
                    ?: "投币失败，请检查网络")
            }
        }
    }

    fun submitComment() {
        if (sendingComment) return
        val token = sessionStore.token
        if (token == null) {
            Toast.makeText(context, "未登录，请先登录", Toast.LENGTH_SHORT).show()
            return
        }
        val userId = sessionStore.userId
        if (userId <= 0L) {
            Toast.makeText(context, "登录信息异常，请退出后重新登录", Toast.LENGTH_SHORT).show()
            return
        }
        val content = commentDraft.trim()
        if (content.isEmpty()) {
            Toast.makeText(context, "评论内容不能为空", Toast.LENGTH_SHORT).show()
            return
        }
        sendingComment = true
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.postComment(
                token = token, content = content, userId = userId,
                postId = postId, parentId = replyingTo?.id ?: 0L,
            ).getOrNull()
            sendingComment = false
            if (resp != null && resp.code == 1) {
                val wasReply = replyingTo != null
                commentDraft = ""
                replyingTo = null
                showWriteComment = false
                Toast.makeText(context, if (wasReply) "回复成功" else "评论成功", Toast.LENGTH_SHORT).show()
                loadDetailAndFirstPage()
            } else {
                Toast.makeText(
                    context,
                    resp?.msg?.takeIf { it.isNotBlank() }?.let { "评论失败：$it" } ?: "评论失败，请检查网络",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun confirmDeleteComment() {
        if (deletingComment) return
        val target = pendingDeleteComment ?: return
        val token = sessionStore.token
        if (token == null) {
            Toast.makeText(context, "未登录，请先登录", Toast.LENGTH_SHORT).show()
            return
        }
        deletingComment = true
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.deleteComment(
                token = token, commentId = target.id,
            ).getOrNull()
            deletingComment = false
            if (resp != null && resp.code == 1) {
                slots = slots.filterNot { it.comment?.id == target.id }
                commentCount = (commentCount - 1).coerceAtLeast(0)
                pendingDeleteComment = null
                Toast.makeText(context, "评论已删除", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    context,
                    resp?.msg?.takeIf { it.isNotBlank() }?.let { "删除失败：$it" } ?: "删除失败，请检查网络",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun onLinkClicked(url: String) {
        val internalId = INTERNAL_POST_LINK_PREFIX
            .takeIf { url.startsWith(it) }
            ?.let { url.substring(it.length) }
            ?.let { INTERNAL_POST_ID_REGEX.find(it)?.value?.toLongOrNull() }
        if (internalId != null) {
            onPostClick(internalId)
        } else {
            pendingLink = url
        }
    }

    LaunchedEffect(postId) { loadDetailAndFirstPage() }

    LaunchedEffect(showReward) {
        if (showReward) fetchCoinBalance()
    }

    val remaining by remember {
        derivedStateOf { (4 + slots.size) - listState.centerItemIndex }
    }
    val shouldLoadMore by remember {
        derivedStateOf { remaining <= PREFETCH_REMAINING }
    }
    LaunchedEffect(shouldLoadMore, currentPage, totalPages, loading, loadingMore, error) {
        if (shouldLoadMore && currentPage < totalPages && !loading && !loadingMore && error == null && detail != null) {
            loadMore(currentPage + 1)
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
                    item { ListHeader { Text("帖子详情") } }

                    when {
                        loading -> { /* First load is covered by the full-screen ring overlay */ }

                        error != null && detail == null -> {
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(error ?: "", color = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.size(4.dp))
                                    PressableButton(onClick = { loadDetailAndFirstPage() }) { Text("重试") }
                                }
                            }
                        }

                        detail == null -> {
                            item { Text("帖子不存在", textAlign = TextAlign.Center) }
                        }

                        else -> {
                            val d = detail!!
                            item {
                                PostDetailCard(
                                    detail = d,
                                    isLiked = isLiked,
                                    likeCount = likeCount,
                                    commentCount = commentCount,
                                    onLikeClick = { toggleLike() },
                                    onRewardClick = { showReward = true },
                                    onImageClick = { url -> previewImage = url },
                                    onLinkClick = { url -> onLinkClicked(url) },
                                    onAuthorClick = { onUserClick(d.userid) },
                                )
                            }

                            item {
                                PressableButton(
                                    onClick = { replyingTo = null; showWriteComment = true },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Comment,
                                        contentDescription = null,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("写评论")
                                }
                            }

                            item { ListHeader { Text("评论 ($commentCount)") } }

                            if (slots.isEmpty() && !loadingMore && error == null) {
                                item {
                                    Text(
                                        text = "暂无评论",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            } else {
                                items(items = slots, key = { it.key }) { slot ->
                                    val c = slot.comment
                                    if (c == null) {
                                        CommentPlaceholderCard()
                                    } else {
                                        CommentItem(
                                            comment = c,
                                            reveal = slot.reveal,
                                            isMine = sessionStore.userId > 0L && c.userid == sessionStore.userId,
                                            onRevealDone = {
                                                slots = slots.map {
                                                    if (it.key == slot.key) it.copy(reveal = false) else it
                                                }
                                            },
                                            onClick = { fullText = (c.nickname.ifEmpty { c.username }) to c.content },
                                            onImageClick = { url -> previewImage = url },
                                            onLinkClick = { url -> onLinkClicked(url) },
                                            onReply = { replyingTo = c; commentDraft = ""; showWriteComment = true },
                                            onDelete = { pendingDeleteComment = c },
                                        )
                                    }
                                }

                                if (error != null) {
                                    item {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(error ?: "", color = MaterialTheme.colorScheme.error)
                                            Spacer(Modifier.size(4.dp))
                                            PressableButton(onClick = { loadMore(currentPage + 1) }) { Text("重试") }
                                        }
                                    }
                                } else if (!hasMore) {
                                    item {
                                        Text(
                                            text = "已全部加载",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (spinnerMounted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .alpha(spinnerAlpha.value),
                contentAlignment = Alignment.Center,
            ) {
                MorphingRingIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    diameter = 48.dp,
                )
            }
        }

        AlertDialog(
            visible = fullText != null,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { fullText = null },
            edgeButton = {
                DialogScaledDensity {
                    SquareEdgeButton(onClick = { fullText = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text(fullText?.first.orEmpty())
                }
            },
            content = {
                val full = fullText?.second.orEmpty()
                items(items = chunkTextPreservingUrls(full, 80)) { chunk ->
                    DialogScaledDensity {
                        LinkifiedText(
                            text = chunk,
                            style = MaterialTheme.typography.bodySmall,
                            onLinkClick = { url -> onLinkClicked(url) },
                        )
                    }
                }
            },
        )

        ImageViewerDialog(
            visible = previewImage != null,
            imageUrl = previewImage,
            onDismiss = { previewImage = null },
        )

        AlertDialog(
            visible = pendingLink != null,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { pendingLink = null },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text("打开链接")
                }
            },
            text = {
                DialogScaledDensity {
                    Text(
                        text = pendingLink.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            confirmButton = {
                DialogScaledDensity {
                    AlertDialogDefaults.ConfirmButton(onClick = {
                        pendingLink?.let { openLinkInExternalApp(context, it) }
                        pendingLink = null
                    })
                }
            },
            dismissButton = {
                DialogScaledDensity {
                    AlertDialogDefaults.DismissButton(onClick = { pendingLink = null })
                }
            },
        )

        AlertDialog(
            visible = showWriteComment,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { if (!sendingComment) showWriteComment = false },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text(
                        replyingTo?.let { "回复 @${it.nickname.ifEmpty { it.username }}" } ?: "写评论",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            content = {
                item {
                    DialogScaledDensity {
                        CommentInputField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            enabled = !sendingComment,
                            placeholder = replyingTo?.let { "回复 @${it.nickname.ifEmpty { it.username }}…" }
                                ?: "写下你的评论…",
                        )
                    }
                }
            },
            edgeButton = {
                DialogScaledDensity {
                    SquareEdgeButton(onClick = { submitComment() }) {
                        Icon(
                            Icons.Rounded.Send,
                            contentDescription = "发送评论",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            },
        )

        AlertDialog(
            visible = showReward,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { if (!rewarding) showReward = false },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text("投币支持", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            content = {
                item {
                    DialogScaledDensity {
                        Column {
                            Text(
                                text = detail?.title.orEmpty(),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.size(2.dp))
                            Text(
                                text = "作者：${detail?.nickname?.ifEmpty { detail?.username }.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = "投币数量",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                item {
                    DialogScaledDensity {
                        RewardAmountChips(
                            amount = rewardAmount,
                            onSelect = { rewardAmount = it.toString() },
                        )
                    }
                }
                item {
                    DialogScaledDensity {
                        InputCard(
                            value = rewardAmount,
                            onValueChange = { v -> if (v.isEmpty() || v.toIntOrNull() != null) rewardAmount = v },
                            placeholder = "自定义数量",
                            enabled = !rewarding,
                            keyboardType = KeyboardType.Number,
                            trailing = {
                                Text("硬币", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            },
                        )
                    }
                }
                item {
                    DialogScaledDensity {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "我的硬币",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.weight(1f),
                            )
                            val balanceText = when {
                                loadingBalance -> "查询中…"
                                coinBalance != null -> "$coinBalance 硬币"
                                else -> "-- 硬币"
                            }
                            Text(
                                text = balanceText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.size(6.dp))
                            androidx.wear.compose.material3.IconButton(
                                onClick = { fetchCoinBalance() },
                                enabled = !loadingBalance,
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "刷新余额")
                            }
                        }
                    }
                }
            },
            edgeButton = {
                DialogScaledDensity {
                    SquareEdgeButton(onClick = { submitReward() }) {
                        if (rewarding) {
                            MorphingRingIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                diameter = 20.dp,
                            )
                        } else {
                            Icon(
                                Icons.Rounded.MonetizationOn,
                                contentDescription = "投币",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            },
        )

        AlertDialog(
            visible = rewardResult != null,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { rewardResult = null },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text(if (rewardResult?.first == true) "投币成功" else "投币失败")
                }
            },
            text = {
                DialogScaledDensity {
                    Text(
                        text = rewardResult?.second.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
            },
            edgeButton = {
                DialogScaledDensity {
                    SquareEdgeButton(onClick = {
                        val success = rewardResult?.first == true
                        rewardResult = null
                        if (success) showReward = false
                    }) {
                        Icon(Icons.Rounded.Check, contentDescription = "完成")
                    }
                }
            },
        )

        AlertDialog(
            visible = pendingDeleteComment != null,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { if (!deletingComment) pendingDeleteComment = null },
            dismissButton = {
                DialogScaledDensity {
                    PressableButton(
                        onClick = { if (!deletingComment) pendingDeleteComment = null },
                        enabled = !deletingComment,
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "取消删除")
                    }
                }
            },
            confirmButton = {
                DialogScaledDensity {
                    PressableButton(
                        onClick = { confirmDeleteComment() },
                        enabled = !deletingComment,
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = "确认删除")
                    }
                }
            },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text("删除评论", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            text = {
                DialogScaledDensity {
                    Text(
                        text = "确定删除这条评论吗？删除后不可恢复。",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
            },
        )
    }
}

@Composable
private fun RewardAmountChips(
    amount: String,
    onSelect: (Int) -> Unit,
) {
    val values = listOf(5, 10, 20, 50, 100)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        values.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEach { value ->
                    val selected = amount == value.toString()
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(shape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                shape,
                            )
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape,
                            )
                            .clickable { onSelect(value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$value",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private sealed interface DetailImageState {
    data object Loading : DetailImageState
    data class Ready(val bitmap: ImageBitmap) : DetailImageState
    data object Failed : DetailImageState
}

@Composable
private fun rememberDetailImageState(url: String?): DetailImageState =
    produceState<DetailImageState>(initialValue = DetailImageState.Loading, url) {
        if (url.isNullOrBlank()) {
            value = DetailImageState.Failed
            return@produceState
        }
        val bytes = XiaoQuApi.downloadImage(url).getOrNull()
        val bitmap = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
        value = if (bitmap != null) DetailImageState.Ready(bitmap) else DetailImageState.Failed
    }.value

@Composable
private fun AvatarImage(url: String?, size: androidx.compose.ui.unit.Dp) {
    val state = rememberDetailImageState(url)
    val bmp = (state as? DetailImageState.Ready)?.bitmap
    val imageAlpha = remember { Animatable(0f) }
    LaunchedEffect(bmp) {
        if (bmp != null) imageAlpha.animateTo(1f, animationSpec = tween(200))
        else imageAlpha.snapTo(0f)
    }
    val baseModifier = Modifier
        .size(size)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceContainer)
    val shimmerModifier = if (state is DetailImageState.Loading) baseModifier.nevaShimmer(shape = CircleShape) else baseModifier
    Box(
        modifier = shimmerModifier,
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "头像",
                modifier = Modifier.fillMaxSize().alpha(imageAlpha.value),
                contentScale = ContentScale.Crop,
            )
        } else if (state is DetailImageState.Failed) {
            Icon(
                Icons.Rounded.Person,
                contentDescription = "头像",
                modifier = Modifier.size(size * 0.6f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ImageThumbnailsRow(
    urls: List<String>,
    onImageClick: (String) -> Unit,
) {
    val valid = urls.filter { it.isNotBlank() }
    if (valid.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        valid.forEach { url ->
            ShimmerThumbnail(url = url, onImageClick = onImageClick)
        }
    }
}

@Composable
private fun ShimmerThumbnail(
    url: String,
    onImageClick: (String) -> Unit,
) {
    val state = rememberDetailImageState(url)
    val bmp = (state as? DetailImageState.Ready)?.bitmap
    val shape = RoundedCornerShape(THUMB_CORNER)
    val imageAlpha = remember { Animatable(0f) }
    LaunchedEffect(bmp) {
        if (bmp != null) imageAlpha.animateTo(1f, animationSpec = tween(200))
        else imageAlpha.snapTo(0f)
    }
    val baseModifier = Modifier
        .size(THUMB_SIZE)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .clickable { onImageClick(url) }
    val shimmerModifier = if (state is DetailImageState.Loading) baseModifier.nevaShimmer(shape = shape) else baseModifier
    Box(
        modifier = shimmerModifier,
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "帖子图片",
                modifier = Modifier.fillMaxSize().alpha(imageAlpha.value),
                contentScale = ContentScale.Crop,
            )
        } else {
            // Static placeholder once loading ends (success with no bitmap or failure).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PlaceholderDefaults.color),
            )
        }
    }
}

@Composable
private fun PostDetailCard(
    detail: PostDetail,
    isLiked: Boolean,
    likeCount: Int,
    commentCount: Int,
    onLikeClick: () -> Unit,
    onRewardClick: () -> Unit,
    onImageClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
    onAuthorClick: () -> Unit,
) {
    Card(onClick = { /* Display only, no click action */ }) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(onClick = onAuthorClick),
        ) {
            AvatarImage(detail.usertx, 32.dp)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = detail.nickname.ifEmpty { detail.username },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = detail.ip_address,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.size(8.dp))
        Text(
            text = detail.title,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.size(4.dp))
        LinkifiedText(
            text = detail.content,
            style = MaterialTheme.typography.bodySmall,
            onLinkClick = onLinkClick,
        )

        if (!detail.img_url.isNullOrEmpty()) {
            Spacer(Modifier.size(8.dp))
            ImageThumbnailsRow(
                urls = detail.img_url.orEmpty(),
                onImageClick = onImageClick,
            )
        }

        Spacer(Modifier.size(8.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "浏览 ${detail.view}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = detail.create_time_ago,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PressableButton(
                    onClick = onLikeClick,
                    modifier = Modifier.height(32.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLiked) MaterialTheme.colorScheme.primary
                                         else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (isLiked) MaterialTheme.colorScheme.onPrimary
                                       else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        Icons.Rounded.Favorite,
                        contentDescription = "点赞",
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("$likeCount", style = MaterialTheme.typography.labelSmall)
                }

                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Comment,
                        contentDescription = "评论",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "$commentCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(onClick = onRewardClick)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.MonetizationOn,
                        contentDescription = "投币",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "投币",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentPlaceholderCard() {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, animationSpec = tween(300)) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha.value)
            .nevaShimmer(shape = CardDefaults.shape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(COMMENT_PLACEHOLDER_HEIGHT)
                .background(PlaceholderDefaults.color),
        )
    }
}

@Composable
private fun CommentItem(
    comment: Comment,
    reveal: Boolean,
    isMine: Boolean,
    onRevealDone: () -> Unit,
    onClick: () -> Unit,
    onImageClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
) {
    val shimmerAlpha = remember { Animatable(if (reveal) 1f else 0f) }
    var shimmerMounted by remember { mutableStateOf(reveal) }
    LaunchedEffect(reveal) {
        if (reveal) {
            shimmerAlpha.animateTo(0f, animationSpec = tween(500))
            shimmerMounted = false
            onRevealDone()
        }
    }
    Box {
        Card(onClick = onClick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarImage(comment.usertx, 28.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = comment.nickname.ifEmpty { comment.username },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(),
                )
            }
            Spacer(Modifier.size(4.dp))
            LinkifiedText(
                text = comment.content,
                style = MaterialTheme.typography.bodySmall,
                onLinkClick = onLinkClick,
                consumeLinkTap = true,
            )

            if (!comment.parentnickname.isNullOrEmpty()) {
                Spacer(Modifier.size(4.dp))
                Text(
                    text = "回复 @${comment.parentnickname}:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                comment.parentcontent?.let { pc ->
                    Text(
                        text = pc,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!comment.image_path.isNullOrEmpty()) {
                Spacer(Modifier.size(8.dp))
                ImageThumbnailsRow(
                    urls = comment.image_path.orEmpty(),
                    onImageClick = onImageClick,
                )
            }

            Spacer(Modifier.size(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = "回复",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onReply() }
                        .padding(2.dp),
                )
                if (isMine) {
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "删除",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onDelete() }
                            .padding(2.dp),
                    )
                }
            }
            Spacer(Modifier.size(2.dp))
            Text(
                text = formatRelativeTime(comment.time),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        if (shimmerMounted) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .alpha(shimmerAlpha.value)
                    .nevaShimmer(shape = CardDefaults.shape),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(PlaceholderDefaults.color),
                )
            }
        }
    }
}


private const val INTERNAL_POST_LINK_PREFIX = "https://api.smallfun.cn/post/"
private val INTERNAL_POST_ID_REGEX = Regex("""\d+""")
private val URL_REGEX = Regex("""https?://[^\s<>"']+""")
private val URL_TRAILING_PUNCT = charArrayOf('。', '，', '！', '？', '；', '：', '、', '）', '】', '》', '"', '\'', ',', '.', '!', '?', ';', ')', ']')
private const val URL_ANNOTATION_TAG = "url"

private fun openLinkInExternalApp(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            Toast.makeText(context, "没有可打开链接的应用", Toast.LENGTH_SHORT).show()
        }
    } catch (_: Throwable) {
        Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun LinkifiedText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    onLinkClick: (String) -> Unit,
    consumeLinkTap: Boolean = false,
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val annotated = remember(text, linkColor) { buildLinkifiedText(text, linkColor) }
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val gestureModifier = if (consumeLinkTap) {
        // Inside a clickable parent (e.g. comment card): consume the tap when it lands on a link
        // so the parent's onClick does not fire.
        Modifier.pointerInput(annotated, onLinkClick) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val result = layoutResult ?: return@awaitEachGesture
                val offset = result.getOffsetForPosition(down.position)
                val url = annotated.getStringAnnotations(URL_ANNOTATION_TAG, offset, offset)
                    .firstOrNull()?.item
                if (url != null) {
                    down.consume()
                    if (waitForUpOrCancellation() != null) onLinkClick(url)
                }
            }
        }
    } else {
        Modifier.pointerInput(annotated, onLinkClick) {
            detectTapGestures { pos ->
                val result = layoutResult ?: return@detectTapGestures
                val offset = result.getOffsetForPosition(pos)
                annotated.getStringAnnotations(URL_ANNOTATION_TAG, offset, offset)
                    .firstOrNull()?.item?.let(onLinkClick)
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        onTextLayout = { layoutResult = it },
        modifier = gestureModifier,
    )
}

// Split text into display chunks without cutting through a URL, so link detection stays intact.
private fun chunkTextPreservingUrls(text: String, maxLen: Int): List<String> {
    if (text.length <= maxLen) return listOf(text)
    val urlRanges = URL_REGEX.findAll(text).map { it.range }.toList()
    val chunks = mutableListOf<String>()
    var start = 0
    while (start < text.length) {
        var end = (start + maxLen).coerceAtMost(text.length)
        if (end < text.length) {
            // If the boundary falls inside a URL, extend it past the URL end.
            urlRanges.firstOrNull { it.first < end && it.last >= end }?.let {
                end = (it.last + 1).coerceAtMost(text.length)
            }
        }
        chunks.add(text.substring(start, end))
        start = end
    }
    return chunks
}

private fun buildLinkifiedText(text: String, linkColor: Color): AnnotatedString =
    buildAnnotatedString {
        var cursor = 0
        URL_REGEX.findAll(text).forEach { match ->
            var end = match.range.last + 1
            while (end > match.range.first && text[end - 1] in URL_TRAILING_PUNCT) end--
            if (end <= match.range.first) return@forEach
            append(text.substring(cursor, match.range.first))
            val url = text.substring(match.range.first, end)
            pushStringAnnotation(URL_ANNOTATION_TAG, url)
            withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) {
                append(url)
            }
            pop()
            cursor = end
        }
        append(text.substring(cursor))
    }


@Composable
fun CommentInputField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean = true,
    placeholder: String = "写下你的评论…",
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 150),
        label = "commentInputBorder",
    )
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .border(if (focused) 2.dp else 1.dp, borderColor, shape)
            .padding(12.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Default,
            ),
            interactionSource = interactionSource,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            textStyle = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start,
            ),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}
