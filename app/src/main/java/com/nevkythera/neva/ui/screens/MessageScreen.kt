@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

/**
 * Main message feed with paginated loading and shared loading/placeholder cards.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonGroup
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
import com.nevkythera.neva.api.BrowseHistoryItem
import com.nevkythera.neva.api.MessageNotification
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.data.SessionStore
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.NetworkAvatar
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import kotlinx.coroutines.launch
import com.nevkythera.neva.ui.components.PressableButton

private const val PAGE_SIZE = 5

private const val PREFETCH_REMAINING = PAGE_SIZE + 3

private const val PREFETCH_BATCH_PAGES = 3

data class FeedItem(
    val id: Long,
    val title: String,
    val content: String,
    val time: String,
    val type: Int,
    val avatarUrl: String? = null,
    val authorName: String = "",
    val viewCount: String = "",
    val likeCount: String = "",
    val commentCount: String = "",
)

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

enum class FeedCardStyle {
    Post,
    Message,
    User,
    App,
}

sealed interface FeedSource {
    data object Message : FeedSource
    data object BrowseHistory : FeedSource
    data object Liked : FeedSource
    data object Community : FeedSource
    data class Search(val query: String) : FeedSource
}

private data class FeedPage(
    val items: List<FeedItem>,
    val pagecount: Int,
    val errorMsg: String? = null,
)

private data class MessageSlot(
    val key: String,
    val page: Int = 1,
    val message: FeedItem? = null,
    val reveal: Boolean = false,
)

@Composable
fun MessageScreen(
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
    source: FeedSource = FeedSource.Message,
    onPostClick: (Long) -> Unit = {},
    onSearchClick: () -> Unit = {},
    onPublishClick: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val searchInteractionSource = remember { MutableInteractionSource() }
    val publishInteractionSource = remember { MutableInteractionSource() }
    var slots by remember { mutableStateOf<List<MessageSlot>>(emptyList()) }
    var nextPage by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var inFlightPages by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var firstLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var failedPage by remember { mutableStateOf<Int?>(null) }
    var detailMessage by remember { mutableStateOf<FeedItem?>(null) }
    val hasMore = nextPage <= totalPages
    val hasData = slots.any { it.message != null }
    val listTitle = when (source) {
        FeedSource.Message -> "消息中心"
        FeedSource.BrowseHistory -> "最近浏览"
        FeedSource.Liked -> "我点赞的"
        FeedSource.Community -> "校园社区"
        is FeedSource.Search -> "搜索：${source.query}"
    }

    fun loadPage(page: Int) {
        if (page in inFlightPages || page > totalPages) return
        inFlightPages = inFlightPages + page
        if (page >= nextPage) nextPage = page + 1
        error = null
        failedPage = null
        val token = sessionStore.token
        val needToken = source != FeedSource.Community && source !is FeedSource.Search
        if (needToken && token == null) {
            error = "未登录"
            inFlightPages = inFlightPages - page
            firstLoading = false
            return
        }
        val placeholders = (0 until PAGE_SIZE).map { i ->
            MessageSlot(key = "slot-${page}-${i}", page = page)
        }
        slots = if (page == 1) placeholders else slots + placeholders
        scope.launch {
            val feed: FeedPage? = when (source) {
                FeedSource.Message -> XiaoQuApi.ApiServiceImpl.getMessageNotifications(
                    token = token.orEmpty(), limit = PAGE_SIZE, page = page,
                ).getOrNull()?.let { resp ->
                    if (resp.code == 1) {
                        FeedPage(
                            items = resp.data.list.map { m ->
                                FeedItem(m.id, m.title, m.content, m.time, m.type)
                            },
                            pagecount = resp.data.pagecount,
                        )
                    } else FeedPage(emptyList(), 1, resp.msg)
                }

                FeedSource.BrowseHistory -> XiaoQuApi.ApiServiceImpl.getBrowseHistory(
                    token = token.orEmpty(), limit = PAGE_SIZE, page = page,
                ).getOrNull()?.let { resp ->
                    if (resp.code == 1) {
                        FeedPage(
                            items = resp.data.list.map { b ->
                                FeedItem(
                                    id = b.postid, title = b.title, content = b.content,
                                    time = b.create_time, type = 6,
                                    avatarUrl = b.usertx, authorName = b.nickname.ifBlank { b.username },
                                    viewCount = b.view, likeCount = b.thumbs, commentCount = b.comment,
                                )
                            },
                            pagecount = resp.data.pagecount,
                        )
                    } else FeedPage(emptyList(), 1, resp.msg)
                }

                FeedSource.Liked -> XiaoQuApi.ApiServiceImpl.getLikesRecords(
                    token = token.orEmpty(), limit = PAGE_SIZE, page = page,
                ).getOrNull()?.let { resp ->
                    if (resp.code == 1) {
                        FeedPage(
                            items = resp.data.list.map { p ->
                                FeedItem(
                                    id = p.postid, title = p.title, content = p.content,
                                    time = p.create_time, type = 3,
                                    avatarUrl = p.usertx, authorName = p.nickname.ifBlank { p.username },
                                    viewCount = p.view, likeCount = p.thumbs, commentCount = p.comment,
                                )
                            },
                            pagecount = resp.data.pagecount,
                        )
                    } else FeedPage(emptyList(), 1, resp.msg)
                }

                FeedSource.Community -> XiaoQuApi.ApiServiceImpl.getPostsList(
                    limit = PAGE_SIZE, page = page,
                    sort = "create_time", sortOrder = "desc",
                ).getOrNull()?.let { resp ->
                    if (resp.code == 1) {
                        FeedPage(
                            items = resp.data.list.map { p ->
                                FeedItem(
                                    id = p.postid, title = p.title, content = p.content,
                                    time = p.create_time, type = 6,
                                    avatarUrl = p.usertx, authorName = p.nickname.ifBlank { p.username },
                                    viewCount = p.view, likeCount = p.thumbs, commentCount = p.comment,
                                )
                            },
                            pagecount = resp.data.pagecount,
                        )
                    } else FeedPage(emptyList(), 1, resp.msg)
                }

                is FeedSource.Search -> XiaoQuApi.ApiServiceImpl.searchPosts(
                    query = source.query, limit = PAGE_SIZE, page = page,
                    sort = "create_time", sortOrder = "desc",
                ).getOrNull()?.let { resp ->
                    if (resp.code == 1) {
                        FeedPage(
                            items = resp.data.list.map { p ->
                                FeedItem(
                                    id = p.postid, title = p.title, content = p.content,
                                    time = p.create_time, type = 6,
                                    avatarUrl = p.usertx, authorName = p.nickname.ifBlank { p.username },
                                    viewCount = p.view, likeCount = p.thumbs, commentCount = p.comment,
                                )
                            },
                            pagecount = resp.data.pagecount,
                        )
                    } else FeedPage(emptyList(), 1, resp.msg)
                }
            }
            if (feed != null && feed.errorMsg == null) {
                val newList = feed.items
                var dataIndex = 0
                slots = slots.mapNotNull { slot ->
                    if (slot.page == page && slot.message == null) {
                        val msg = newList.getOrNull(dataIndex)
                        if (msg != null) {
                            dataIndex++
                            slot.copy(message = msg, reveal = true)
                        } else {
                            null
                        }
                    } else {
                        slot
                    }
                }
                if (dataIndex < newList.size) {
                    slots = slots + newList.drop(dataIndex).mapIndexed { i, msg ->
                        MessageSlot(
                            key = "msg-${msg.id}-${dataIndex + i}",
                            page = page,
                            message = msg,
                            reveal = true,
                        )
                    }
                }
                if (newList.isEmpty() && page > 1) {
                    totalPages = minOf(totalPages, page)
                    nextPage = maxOf(nextPage, page + 1)
                } else {
                    totalPages = maxOf(totalPages, feed.pagecount.coerceAtLeast(1))
                }
            } else {
                error = feed?.errorMsg?.takeIf { it.isNotBlank() }?.let { "加载失败：$it" }
                    ?: "加载失败，请检查网络"
                failedPage = page
                slots = slots.filterNot { it.page == page && it.message == null }
            }
            inFlightPages = inFlightPages - page
            firstLoading = false
        }
    }

    LaunchedEffect(Unit) { loadPage(1) }

    val remaining by remember {
        derivedStateOf {
            (1 + slots.size) - listState.centerItemIndex
        }
    }
    val shouldLoadMore by remember {
        derivedStateOf {
            remaining <= PREFETCH_REMAINING
        }
    }
    LaunchedEffect(shouldLoadMore, nextPage, totalPages, error) {
        if (!shouldLoadMore || error != null) return@LaunchedEffect
        val start = nextPage
        repeat(PREFETCH_BATCH_PAGES) { offset ->
            val p = start + offset
            if (p <= totalPages) loadPage(p)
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
                    item {
                        ListHeader { Text(listTitle) }
                    }

                    if (source == FeedSource.Community) {
                        item {
                            ButtonGroup {
                                PressableButton(
                                    onClick = onSearchClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .animateWidth(searchInteractionSource),
                                    interactionSource = searchInteractionSource,
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = "搜索帖子")
                                    }
                                }
                                PressableButton(
                                    onClick = onPublishClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .animateWidth(publishInteractionSource),
                                    interactionSource = publishInteractionSource,
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "发布帖子")
                                    }
                                }
                            }
                        }
                    }

                    when {
                        error != null && !hasData -> {
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(error ?: "", color = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.size(4.dp))
                                    PressableButton(onClick = { loadPage(1) }) { Text("重试") }
                                }
                            }
                        }

                        slots.isEmpty() && !firstLoading -> {
                            item {
                                Text(
                                    if (source == FeedSource.Community || source is FeedSource.Search) "暂无帖子" else "暂无消息",
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        else -> {
                            items(items = slots, key = { it.key }) { slot ->
                                val msg = slot.message
                                val cardStyle = if (source == FeedSource.Message) {
                                    FeedCardStyle.Message
                                } else {
                                    FeedCardStyle.Post
                                }
                                if (msg == null) {
                                    LoadingPlaceholderCard(style = cardStyle)
                                } else {
                                    MessageItem(
                                        message = msg,
                                        reveal = slot.reveal,
                                        style = cardStyle,
                                        onRevealDone = {
                                            slots = slots.map {
                                                if (it.key == slot.key) it.copy(reveal = false) else it
                                            }
                                        },
                                        onClick = {
                                            if (source == FeedSource.Message) {
                                                detailMessage = msg
                                            } else {
                                                onPostClick(msg.id)
                                            }
                                        },
                                    )
                                }
                            }

                            if (error != null) {
                                item {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(error ?: "", color = MaterialTheme.colorScheme.error)
                                        Spacer(Modifier.size(4.dp))
                                        PressableButton(onClick = { failedPage?.let { loadPage(it) } ?: loadPage(nextPage) }) { Text("重试") }
                                    }
                                }
                            } else if (!hasMore && inFlightPages.isEmpty() && !firstLoading) {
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

        AlertDialog(
            visible = detailMessage != null,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { detailMessage = null },
            edgeButton = {
                DialogScaledDensity {
                    SquareEdgeButton(onClick = { detailMessage = null }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                        )
                    }
                }
            },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text(detailMessage?.title.orEmpty())
                }
            },
            content = {
                val full = detailMessage?.content.orEmpty()
                if (full.length > 80) {
                    items(items = full.chunked(80)) { chunk ->
                        DialogScaledDensity {
                            Text(text = chunk, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    item {
                        DialogScaledDensity {
                            Text(text = full, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
        )
    }
}

@Composable
fun LoadingPlaceholderCard(style: FeedCardStyle = FeedCardStyle.Post) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(300))
    }
    Box(modifier = Modifier.alpha(alpha.value)) {
        MessageItem(
            message = FeedItem(id = -1L, title = "", content = "占位", time = "", type = 0),
            reveal = false,
            loading = true,
            onRevealDone = {},
            onClick = {},
            style = style,
        )
    }
}

@Composable
fun MessageItem(
    message: FeedItem,
    reveal: Boolean,
    onRevealDone: () -> Unit,
    onClick: () -> Unit,
    style: FeedCardStyle = FeedCardStyle.Post,
    loading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    when (style) {
        FeedCardStyle.User -> UserAvatarCard(message = message, modifier = modifier, onClick = onClick)
        FeedCardStyle.App -> AppCard(
            message = message,
            reveal = reveal,
            loading = loading,
            onRevealDone = onRevealDone,
            onClick = onClick,
            modifier = modifier,
        )
        FeedCardStyle.Message -> MessageCard(
            message = message,
            reveal = reveal,
            loading = loading,
            onRevealDone = onRevealDone,
            onClick = onClick,
            modifier = modifier,
        )
        FeedCardStyle.Post -> PostCard(
            message = message,
            reveal = reveal,
            loading = loading,
            onRevealDone = onRevealDone,
            onClick = onClick,
            modifier = modifier,
        )
    }
}

@Composable
private fun MessageCard(
    message: FeedItem,
    reveal: Boolean,
    onRevealDone: () -> Unit,
    onClick: () -> Unit,
    loading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shimmerAlpha = remember { Animatable(if (reveal || loading) 1f else 0f) }
    var shimmerMounted by remember { mutableStateOf(reveal || loading) }
    LaunchedEffect(reveal, loading) {
        if (loading) return@LaunchedEffect
        if (reveal) {
            shimmerAlpha.animateTo(0f, animationSpec = tween(500))
            shimmerMounted = false
            onRevealDone()
        }
    }
    val relativeTime = formatRelativeTime(message.time)

    Box(modifier = modifier) {
        Card(onClick = onClick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = message.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(),
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = "通知",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.size(4.dp))
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodySmall,
                minLines = 3,
                maxLines = 3,
            )
            Spacer(Modifier.size(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = relativeTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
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

@Composable
private fun UserAvatarCard(
    message: FeedItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(80.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        NetworkAvatar(
            url = message.avatarUrl,
            modifier = Modifier.size(60.dp),
            contentDescription = "用户头像",
        )
        Spacer(Modifier.size(4.dp))
        Text(
            text = message.title,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(),
        )
    }
}

@Composable
private fun AppCard(
    message: FeedItem,
    reveal: Boolean,
    onRevealDone: () -> Unit,
    onClick: () -> Unit,
    loading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shimmerAlpha = remember { Animatable(if (reveal || loading) 1f else 0f) }
    var shimmerMounted by remember { mutableStateOf(reveal || loading) }
    LaunchedEffect(reveal, loading) {
        if (loading) return@LaunchedEffect
        if (reveal) {
            shimmerAlpha.animateTo(0f, animationSpec = tween(500))
            shimmerMounted = false
            onRevealDone()
        }
    }
    Box(modifier = modifier) {
        Card(onClick = onClick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NetworkAvatar(
                    url = message.avatarUrl,
                    modifier = Modifier.size(32.dp),
                    contentDescription = "应用图标",
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = message.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            if (message.content.isNotBlank()) {
                Spacer(Modifier.size(4.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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

@Composable
private fun PostCard(
    message: FeedItem,
    reveal: Boolean,
    onRevealDone: () -> Unit,
    onClick: () -> Unit,
    loading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shimmerAlpha = remember { Animatable(if (reveal || loading) 1f else 0f) }
    var shimmerMounted by remember { mutableStateOf(reveal || loading) }
    LaunchedEffect(reveal, loading) {
        if (loading) return@LaunchedEffect
        if (reveal) {
            shimmerAlpha.animateTo(0f, animationSpec = tween(500))
            shimmerMounted = false
            onRevealDone()
        }
    }
    val relativeTime = formatRelativeTime(message.time)

    Box(modifier = modifier) {
        Card(onClick = onClick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NetworkAvatar(
                    url = message.avatarUrl,
                    modifier = Modifier.size(26.dp),
                    contentDescription = "发帖人头像",
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = message.authorName.ifBlank { "系统通知" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(),
                )
            }
            Spacer(Modifier.size(4.dp))
            Text(
                text = message.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee(),
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodySmall,
                minLines = 5,
                maxLines = 5,
            )
            Spacer(Modifier.size(4.dp))
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = relativeTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.size(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatItem(Icons.Rounded.Favorite, "点赞数", message.likeCount)
                    StatItem(Icons.Rounded.Comment, "评论数", message.commentCount)
                    StatItem(Icons.Rounded.Visibility, "浏览量", message.viewCount)
                }
            }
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

@Composable
private fun StatItem(
    icon: ImageVector,
    contentDescription: String,
    count: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = count,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
