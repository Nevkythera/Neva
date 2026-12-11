@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

/**
 * App plaza feed with category filtering and paginated loading.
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
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.api.AppItem
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.components.SquareEdgeButton
import kotlinx.coroutines.launch
import com.nevkythera.neva.ui.components.PressableButton

@Composable
fun AppPlazaScreen(
    listState: ScalingLazyListState,
    onAppClick: (Long, Long) -> Unit,
    onSearchClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var slots by remember { mutableStateOf<List<AppSlot>>(emptyList()) }
    var nextPage by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var inFlightPages by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var firstLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var failedPage by remember { mutableStateOf<Int?>(null) }

    var currentCategory by remember { mutableStateOf<String?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    val hasMore = nextPage <= totalPages
    val hasData = slots.any { it.item != null }

    fun loadPage(page: Int, category: String?) {
        if (page in inFlightPages || page > totalPages) return
        inFlightPages = inFlightPages + page
        if (page >= nextPage) nextPage = page + 1
        error = null
        failedPage = null

        val placeholders = (0 until PAGE_SIZE).map { i ->
            AppSlot(key = "slot-${page}-${i}", page = page)
        }
        slots = if (page == 1) placeholders else slots + placeholders
        scope.launch {
            val (catId, subCatId) = parseCategory(category)
            val resp = XiaoQuApi.ApiServiceImpl.getAppsList(
                limit = PAGE_SIZE, page = page,
                categoryId = catId, subCategoryId = subCatId,
                sort = "update_time", sortOrder = "desc",
            ).getOrNull()
            if (resp != null && resp.code == 1) {
                val newList = resp.data.list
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
                        AppSlot(
                            key = "app-${item.id}-${dataIndex + i}",
                            page = page, item = item, reveal = true,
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

    fun selectCategory(category: String?) {
        if (category == currentCategory) return
        currentCategory = category
        slots = emptyList()
        nextPage = 1
        totalPages = 1
        inFlightPages = emptySet()
        firstLoading = true
        failedPage = null
        error = null
        loadPage(1, category)
    }

    LaunchedEffect(Unit) { loadPage(1, currentCategory) }

    val remaining by remember {
        derivedStateOf { (2 + slots.size) - listState.centerItemIndex }
    }
    val shouldLoadMore by remember { derivedStateOf { remaining <= PREFETCH_REMAINING } }
    LaunchedEffect(shouldLoadMore, nextPage, totalPages, error) {
        if (!shouldLoadMore || error != null) return@LaunchedEffect
        val start = nextPage
        repeat(PREFETCH_BATCH_PAGES) { offset ->
            val p = start + offset
            if (p <= totalPages) loadPage(p, currentCategory)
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
                    item { ListHeader { Text("应用广场") } }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PressableButton(
                                onClick = { showCategoryDialog = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("分类：${categoryName(currentCategory)} ▼")
                            }
                            FilledIconButton(onClick = onSearchClick) {
                                Icon(Icons.Rounded.Search, contentDescription = "搜索应用")
                            }
                        }
                    }

                    when {
                        error != null && !hasData -> {
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(error ?: "", color = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.height(4.dp))
                                    PressableButton(onClick = { loadPage(1, currentCategory) }) { Text("重试") }
                                }
                            }
                        }
                        slots.isEmpty() && !firstLoading -> {
                            item {
                                Text(
                                    if (hasMore) "暂无应用" else "已全部加载",
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        else -> {
                            items(items = slots, key = { it.key }) { slot ->
                                val item = slot.item
                                if (item == null) {
                                    LoadingPlaceholderCard(style = FeedCardStyle.App)
                                } else {
                                    MessageItem(
                                        message = item.toFeedItem(),
                                        reveal = slot.reveal,
                                        style = FeedCardStyle.App,
                                        onRevealDone = {
                                            slots = slots.map {
                                                if (it.key == slot.key) it.copy(reveal = false) else it
                                            }
                                        },
                                        onClick = { onAppClick(item.id, item.apps_version_id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCategoryDialog) {
            androidx.wear.compose.material3.AlertDialog(
                visible = true,
                properties = DialogProperties(decorFitsSystemWindows = false),
                onDismissRequest = { showCategoryDialog = false },
                edgeButton = {
                    DialogScaledDensity {
                        SquareEdgeButton(onClick = { showCategoryDialog = false }) { Text("返回") }
                    }
                },
                title = {
                    DialogScaledDensity {
                        OpaqueDialogWindow()
                        Text("选择分类")
                    }
                },
                content = {
                    CATEGORIES.forEach { (id, name) ->
                        item {
                            DialogScaledDensity {
                                PressableButton(
                                    onClick = {
                                        selectCategory(id)
                                        showCategoryDialog = false
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(if (id == currentCategory) "$name ✓" else name)
                                }
                            }
                        }
                    }
                },
            )
        }
    }
}

fun AppItem.toFeedItem(): FeedItem = FeedItem(
    id = id,
    title = appname,
    content = if (download_count > 0) "$app_size · ${download_count}次下载" else app_size,
    time = create_time,
    type = 0,
    avatarUrl = app_icon,
)

data class AppSlot(
    val key: String,
    val page: Int = 1,
    val item: AppItem? = null,
    val reveal: Boolean = false,
)

private const val PAGE_SIZE = 5
private const val PREFETCH_REMAINING = PAGE_SIZE + 3
private const val PREFETCH_BATCH_PAGES = 3

private val CATEGORIES: List<Pair<String?, String>> = listOf(
    null to "最新分享",
    "45_47" to "影音阅读",
    "45_55" to "音乐听歌",
    "45_61" to "休闲娱乐",
    "45_58" to "文件管理",
    "45_59" to "图像摄影",
    "45_53" to "输入方式",
    "45_54" to "生活出行",
    "45_50" to "社交通讯",
    "45_56" to "上网浏览",
    "45_60" to "其他类型",
    "45_62" to "跑酷竞技",
)

private fun categoryName(id: String?): String =
    CATEGORIES.firstOrNull { it.first == id }?.second ?: "最新分享"

/** "45_47" → (45, 47)；null / "null_null" → (null, null)。 */
private fun parseCategory(id: String?): Pair<Int?, Int?> {
    if (id == null || id == "null_null") return null to null
    val parts = id.split("_")
    return parts.getOrNull(0)?.toIntOrNull() to parts.getOrNull(1)?.toIntOrNull()
}
