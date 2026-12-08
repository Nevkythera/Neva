@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

/**
 * Following feed with paginated posts, edge-faded rows, and async reveal placeholders.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.PlaceholderDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.api.UserItem
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.data.SessionStore
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.nevaShimmer
import kotlinx.coroutines.launch

private const val FOLLOW_LIMIT = 30
private const val POST_PAGE_SIZE = 5
private const val PREFETCH_REMAINING = POST_PAGE_SIZE + 3
private const val PREFETCH_BATCH_PAGES = 3

private val USER_PLACEHOLDER_WIDTH = 80.dp
private val USER_PLACEHOLDER_HEIGHT = 88.dp
private val USER_PLACEHOLDER_AVATAR = 60.dp
private val EDGE_FADE_WIDTH = 20.dp

private data class FollowingPostSlot(
    val key: String,
    val page: Int = 1,
    val item: FeedItem? = null,
    val reveal: Boolean = false,
)

@Composable
fun FollowingScreen(
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
    onLoginClick: () -> Unit,
    onPostClick: (Long) -> Unit,
    onUserClick: (Long) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val token = sessionStore.token
    var followingUsers by remember { mutableStateOf<List<UserItem>>(emptyList()) }
    var usersLoading by remember { mutableStateOf(true) }
    var slots by remember { mutableStateOf<List<FollowingPostSlot>>(emptyList()) }
    var nextPage by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var inFlightPages by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var failedPage by remember { mutableStateOf<Int?>(null) }
    var initialized by remember { mutableStateOf(false) }

    fun loadPage(page: Int) {
        val currentToken = token ?: return
        if (page in inFlightPages || page > totalPages) return
        inFlightPages = inFlightPages + page
        if (page >= nextPage) nextPage = page + 1
        val placeholders = (0 until POST_PAGE_SIZE).map { i ->
            FollowingPostSlot(key = "slot-$page-$i", page = page)
        }
        slots = if (page == 1) placeholders else slots + placeholders
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.getMyFollowingPosts(
                token = currentToken, limit = POST_PAGE_SIZE, page = page,
            ).getOrNull()
            if (resp != null && resp.code == 1) {
                val posts = resp.data.list
                    .sortedByDescending { it.create_time }
                    .map {
                        FeedItem(
                            id = it.postid, title = it.title, content = it.content,
                            time = it.create_time, type = 6,
                            avatarUrl = it.usertx, authorName = it.nickname.ifBlank { it.username },
                            viewCount = it.view,
                        )
                    }
                var dataIndex = 0
                slots = slots.mapNotNull { slot ->
                    if (slot.page == page && slot.item == null) {
                        val item = posts.getOrNull(dataIndex)
                        if (item != null) {
                            dataIndex++
                            slot.copy(item = item, reveal = true)
                        } else {
                            null
                        }
                    } else {
                        slot
                    }
                }
                if (dataIndex < posts.size) {
                    slots = slots + posts.drop(dataIndex).mapIndexed { i, item ->
                        FollowingPostSlot(
                            key = "post-${item.id}-${dataIndex + i}",
                            page = page,
                            item = item,
                            reveal = true,
                        )
                    }
                }
                if (posts.isEmpty() && page > 1) {
                    totalPages = minOf(totalPages, page)
                    nextPage = maxOf(nextPage, page + 1)
                } else {
                    totalPages = maxOf(totalPages, resp.data.pagecount.coerceAtLeast(1))
                }
            } else {
                failedPage = page
                slots = slots.filterNot { it.page == page && it.item == null }
            }
            inFlightPages = inFlightPages - page
        }
    }

    LaunchedEffect(token) {
        val currentToken = token
        if (currentToken == null) {
            followingUsers = emptyList()
            slots = emptyList()
            nextPage = 1
            totalPages = 1
            inFlightPages = emptySet()
            failedPage = null
            usersLoading = false
            initialized = true
            return@LaunchedEffect
        }
        val resp = XiaoQuApi.ApiServiceImpl.getFollowList(
            token = currentToken, limit = FOLLOW_LIMIT, page = 1,
        ).getOrNull()
        followingUsers = if (resp != null && resp.code == 1) resp.data.list else emptyList()
        usersLoading = false
        initialized = true
        loadPage(1)
    }

    val remaining by remember {
        derivedStateOf { (2 + slots.size) - listState.centerItemIndex }
    }
    val shouldLoadMore by remember {
        derivedStateOf { remaining <= PREFETCH_REMAINING }
    }
    LaunchedEffect(shouldLoadMore, nextPage, totalPages, initialized, token) {
        if (token == null || !initialized || !shouldLoadMore || failedPage != null) return@LaunchedEffect
        val start = nextPage
        repeat(PREFETCH_BATCH_PAGES) { offset ->
            val p = start + offset
            if (p <= totalPages) loadPage(p)
        }
    }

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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { ListHeader { Text("我的关注") } }

                if (token == null) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("还没登录呢TvT", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.size(8.dp))
                            Button(onClick = onLoginClick) { Text("→") }
                        }
                    }
                } else {
                    item {
                        when {
                            usersLoading -> FollowUserPlaceholderRow()
                            followingUsers.isEmpty() -> Text(
                                text = "还没有关注的人",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            else -> EdgeFadedHorizontalRow {
                                Spacer(Modifier.width(EDGE_FADE_WIDTH))
                                followingUsers.forEach { user ->
                                    MessageItem(
                                        message = FeedItem(
                                            id = user.id,
                                            title = user.nickname.ifBlank { user.username },
                                            content = "",
                                            time = "",
                                            type = 0,
                                            avatarUrl = user.usertx,
                                        ),
                                        style = FeedCardStyle.User,
                                        reveal = false,
                                        onRevealDone = {},
                                        onClick = { onUserClick(user.id) },
                                    )
                                }
                                Spacer(Modifier.width(EDGE_FADE_WIDTH))
                            }
                        }
                    }

                    items(items = slots, key = { it.key }) { slot ->
                        val item = slot.item
                        if (item == null) {
                            FollowingPostPlaceholder()
                        } else {
                            MessageItem(
                                message = item,
                                reveal = slot.reveal,
                                style = FeedCardStyle.Post,
                                onRevealDone = {
                                    slots = slots.map {
                                        if (it.key == slot.key) it.copy(reveal = false) else it
                                    }
                                },
                                onClick = { onPostClick(item.id) },
                            )
                        }
                    }

                    when {
                        failedPage != null -> item {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("加载失败，请检查网络", color = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.size(4.dp))
                                Button(onClick = {
                                    val page = failedPage ?: return@Button
                                    failedPage = null
                                    loadPage(page)
                                }) { Text("重试") }
                            }
                        }
                        nextPage > totalPages && slots.isNotEmpty() &&
                            slots.all { it.item != null } && inFlightPages.isEmpty() -> item {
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

@Composable
private fun FollowUserPlaceholderRow() {
    EdgeFadedHorizontalRow {
        Spacer(Modifier.width(EDGE_FADE_WIDTH))
        repeat(3) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(USER_PLACEHOLDER_WIDTH)
                    .height(USER_PLACEHOLDER_HEIGHT)
                    .clip(CardDefaults.shape)
                    .background(PlaceholderDefaults.color),
            ) {
                Spacer(Modifier.size(10.dp))
                Box(
                    modifier = Modifier
                        .size(USER_PLACEHOLDER_AVATAR)
                        .nevaShimmer(shape = CircleShape),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                    )
                }
                Spacer(Modifier.size(6.dp))
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                )
            }
        }
        Spacer(Modifier.width(EDGE_FADE_WIDTH))
    }
}

@Composable
private fun FollowingPostPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .nevaShimmer(shape = CardDefaults.shape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .background(PlaceholderDefaults.color),
        )
    }
}

@Composable
private fun EdgeFadedHorizontalRow(
    content: @Composable RowScope.() -> Unit,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    val w = size.width
                    if (w <= 0f) return@drawWithContent
                    val fadePx = EDGE_FADE_WIDTH.toPx().coerceAtMost(w / 2f)
                    val edge = (fadePx / w).coerceIn(0f, 0.5f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0f to backgroundColor,
                                edge to Color.Transparent,
                                1f - edge to Color.Transparent,
                                1f to backgroundColor,
                            ),
                            startX = 0f,
                            endX = w,
                        ),
                    )
                },
        )
    }
}
