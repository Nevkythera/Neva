@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

/**
 * Post search screen with paginated results.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.ui.components.InputCard
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import kotlinx.coroutines.launch
import com.nevkythera.neva.ui.components.PressableButton

@Composable
fun PostSearchScreen(
    listState: ScalingLazyListState,
    initialQuery: String = "",
    onPostClick: (Long) -> Unit,
) {
    var query by remember { mutableStateOf(initialQuery) }
    var submittedQuery by remember { mutableStateOf(initialQuery) }
    val scope = rememberCoroutineScope()
    var slots by remember { mutableStateOf<List<PostSearchSlot>>(emptyList()) }
    var nextPage by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var inFlightPages by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var firstLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var failedPage by remember { mutableStateOf<Int?>(null) }

    val hasData = slots.any { it.item != null }

    fun loadPage(page: Int, keyword: String) {
        if (keyword.isBlank()) return
        if (page in inFlightPages || page > totalPages) return
        inFlightPages = inFlightPages + page
        if (page >= nextPage) nextPage = page + 1
        error = null
        failedPage = null

        val placeholders = (0 until SEARCH_PAGE_SIZE).map { i ->
            PostSearchSlot(key = "slot-${page}-${i}", page = page)
        }
        slots = if (page == 1) placeholders else slots + placeholders
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.searchPosts(
                query = keyword,
                limit = SEARCH_PAGE_SIZE,
                page = page,
                sort = "create_time",
                sortOrder = "desc",
            ).getOrNull()
            if (resp != null && resp.code == 1) {
                val newList = resp.data.list.map { p ->
                    FeedItem(
                        id = p.postid,
                        title = p.title,
                        content = p.content,
                        time = p.create_time,
                        type = 6,
                        avatarUrl = p.usertx,
                        authorName = p.nickname.ifBlank { p.username },
                        viewCount = p.view,
                    )
                }
                var dataIndex = 0
                slots = slots.mapNotNull { slot ->
                    if (slot.page == page && slot.item == null) {
                        val item = newList.getOrNull(dataIndex)
                        if (item != null) {
                            dataIndex++
                            slot.copy(item = item, reveal = true)
                        } else null
                    } else slot
                }
                if (dataIndex < newList.size) {
                    slots = slots + newList.drop(dataIndex).mapIndexed { i, item ->
                        PostSearchSlot(
                            key = "msg-${item.id}-${dataIndex + i}",
                            page = page,
                            item = item,
                            reveal = true,
                        )
                    }
                }
                if (newList.isEmpty() && page > 1) {
                    totalPages = minOf(totalPages, page)
                    nextPage = maxOf(nextPage, page + 1)
                } else {
                    totalPages = maxOf(totalPages, resp.data.pagecount.coerceAtLeast(1))
                }
            } else {
                error = resp?.msg?.takeIf { it.isNotBlank() }?.let { "加载失败：$it" }
                    ?: "加载失败，请检查网络"
                failedPage = page
                slots = slots.filterNot { it.page == page && it.item == null }
            }
            inFlightPages = inFlightPages - page
            firstLoading = false
        }
    }

    fun submit() {
        val q = query.trim()
        if (q.isEmpty()) return
        submittedQuery = q
        slots = emptyList()
        nextPage = 1
        totalPages = 1
        inFlightPages = emptySet()
        firstLoading = true
        failedPage = null
        error = null
        loadPage(1, q)
    }

    LaunchedEffect(Unit) {
        if (submittedQuery.isNotBlank()) loadPage(1, submittedQuery) else firstLoading = false
    }

    val remaining by remember {
        derivedStateOf { (2 + slots.size) - listState.centerItemIndex }
    }
    val shouldLoadMore by remember { derivedStateOf { remaining <= SEARCH_PREFETCH_REMAINING } }
    LaunchedEffect(shouldLoadMore, nextPage, totalPages, error, submittedQuery) {
        if (!shouldLoadMore || error != null || submittedQuery.isBlank()) return@LaunchedEffect
        val start = nextPage
        repeat(SEARCH_PREFETCH_BATCH_PAGES) { offset ->
            val p = start + offset
            if (p <= totalPages) loadPage(p, submittedQuery)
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
                    item { ListHeader { Text("搜索帖子") } }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                InputCard(
                                    value = query,
                                    onValueChange = { query = it },
                                    placeholder = "搜索帖子",
                                )
                            }
                            FilledIconButton(onClick = { submit() }) {
                                Icon(Icons.Rounded.Search, contentDescription = "搜索")
                            }
                        }
                    }

                    when {
                        submittedQuery.isBlank() -> {
                            item { Text("输入关键词搜索帖子", textAlign = TextAlign.Center) }
                        }
                        error != null && !hasData -> {
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(error ?: "", color = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.height(4.dp))
                                    PressableButton(onClick = { loadPage(1, submittedQuery) }) { Text("重试") }
                                }
                            }
                        }
                        slots.isEmpty() && !firstLoading -> {
                            item { Text("未找到相关帖子", textAlign = TextAlign.Center) }
                        }
                        else -> {
                            items(items = slots, key = { it.key }) { slot ->
                                val item = slot.item
                                if (item == null) {
                                    LoadingPlaceholderCard(style = FeedCardStyle.Post)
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
                        }
                    }
                }
            }
        }
    }
}

private data class PostSearchSlot(
    val key: String,
    val page: Int = 1,
    val item: FeedItem? = null,
    val reveal: Boolean = false,
)

private const val SEARCH_PAGE_SIZE = 5
private const val SEARCH_PREFETCH_REMAINING = SEARCH_PAGE_SIZE + 3
private const val SEARCH_PREFETCH_BATCH_PAGES = 3
