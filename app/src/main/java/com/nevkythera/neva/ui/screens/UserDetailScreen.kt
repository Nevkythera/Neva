/**
 * Other user's profile screen: avatar, signature, stats, follow toggle and the user's posts.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.api.Post
import com.nevkythera.neva.api.UserInformationData
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.data.SessionStore
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.ImageViewerDialog
import com.nevkythera.neva.ui.components.LocalSquareShape
import com.nevkythera.neva.ui.components.MorphingRingIndicator
import com.nevkythera.neva.ui.components.NetworkAvatar
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.components.PressableButton
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.UserStats
import kotlinx.coroutines.launch

private val ROUND_TOP_PADDING = 36.dp
private val ROUND_BOTTOM_PADDING = 52.dp
private const val POSTS_PAGE_SIZE = 10

@Composable
fun UserDetailScreen(
    userId: Long,
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
    onPostClick: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val isSquare = LocalSquareShape.current

    // Enter at the very first item instead of the default second-item centering.
    LaunchedEffect(Unit) {
        listState.scrollToItem(0)
    }

    var user by remember { mutableStateOf<UserInformationData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var following by remember { mutableStateOf(false) }
    var followBusy by remember { mutableStateOf(false) }
    var viewAvatar by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }

    var posts by remember { mutableStateOf<List<Post>>(emptyList()) }
    var nextPage by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var postsLoading by remember { mutableStateOf(false) }
    var failedPage by remember { mutableStateOf<Int?>(null) }

    val spinnerAlpha = remember { Animatable(1f) }
    var spinnerMounted by remember { mutableStateOf(true) }
    LaunchedEffect(loading) {
        if (!loading && spinnerAlpha.value > 0f) {
            spinnerAlpha.animateTo(0f, animationSpec = tween(300))
            spinnerMounted = false
        }
    }

    fun loadUser() {
        scope.launch {
            loading = true
            error = null
            val token = sessionStore.token
            if (token == null) {
                error = "请先登录"
                loading = false
                return@launch
            }
            val resp = XiaoQuApi.ApiServiceImpl.getUserInformation(
                userId = userId, token = token,
            ).getOrNull()
            if (resp != null && resp.code == 1) {
                user = resp.data
                following = resp.data.follow_status == "1"
            } else {
                error = resp?.msg?.takeIf { it.isNotBlank() } ?: "加载失败，请检查网络"
            }
            loading = false
        }
    }

    fun loadPosts(page: Int) {
        if (postsLoading || page > totalPages) return
        postsLoading = true
        failedPage = null
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.getPostsList(
                limit = POSTS_PAGE_SIZE, page = page, userId = userId,
            ).getOrNull()
            if (resp != null && resp.code == 1) {
                posts = if (page == 1) resp.data.list else posts + resp.data.list
                totalPages = resp.data.pagecount.coerceAtLeast(1)
                nextPage = page + 1
            } else {
                failedPage = page
            }
            postsLoading = false
        }
    }

    fun toggleFollow() {
        val token = sessionStore.token
        if (token == null) {
            resultMessage = "请先登录"
            return
        }
        if (followBusy) return
        followBusy = true
        scope.launch {
            val resp = XiaoQuApi.ApiServiceImpl.followUser(
                token = token, followedId = userId,
            ).getOrNull()
            if (resp != null && resp.code == 1) {
                following = !following
                user = user?.copy(follow_status = if (following) "1" else "0")
                resultMessage = if (following) "关注成功" else "已取消关注"
            } else {
                resultMessage = resp?.msg?.takeIf { it.isNotBlank() } ?: "操作失败"
            }
            followBusy = false
        }
    }

    LaunchedEffect(userId) {
        loadUser()
        loadPosts(1)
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
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = if (isSquare) {
                    PaddingValues(top = 20.dp, bottom = 20.dp)
                } else {
                    PaddingValues(top = ROUND_TOP_PADDING, bottom = ROUND_BOTTOM_PADDING)
                },
            ) {
                if (error != null) {
                    item {
                        Card(onClick = { loadUser() }) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = error ?: "加载失败",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text("点击重试", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                } else {
                    item {
                        ProfileHeader(
                            data = user,
                            onAvatarClick = {
                                if (user?.usertx?.isNotBlank() == true) viewAvatar = true
                            },
                        )
                    }

                    item {
                        Card(onClick = { /* Display only, no click action */ }, modifier = Modifier.fillMaxWidth()) {
                            UserStats(
                                hierarchy = user?.hierarchy,
                                exp = user?.exp,
                                postcount = user?.postcount,
                                followerscount = user?.followerscount,
                                fanscount = user?.fanscount,
                                likecount = user?.likecount,
                            )
                        }
                    }

                    if (user?.id != sessionStore.userId) {
                        item {
                            PressableButton(
                                onClick = { toggleFollow() },
                                enabled = !followBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(CardDefaults.Height),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (following) MaterialTheme.colorScheme.surfaceContainer
                                                     else MaterialTheme.colorScheme.primary,
                                    contentColor = if (following) MaterialTheme.colorScheme.onSurfaceVariant
                                                   else MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Icon(
                                    imageVector = if (following) Icons.Rounded.Check else Icons.Rounded.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (following) "已关注" else "关注")
                            }
                        }
                    }

                    item {
                        Text(
                            text = "TA的帖子",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }

                    if (posts.isEmpty() && !postsLoading && !loading && failedPage == null) {
                        item {
                            Card(onClick = {}) {
                                Text(
                                    text = "还没有发过帖子",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    posts.forEach { post ->
                        item(key = "user-post-${post.postid}") {
                            UserPostCard(post = post, onClick = { onPostClick(post.postid) })
                        }
                    }

                    if (failedPage != null) {
                        item {
                            PressableButton(onClick = { loadPosts(failedPage ?: 1) }) {
                                Text("加载失败，点击重试")
                            }
                        }
                    } else if (nextPage <= totalPages) {
                        item {
                            PressableButton(
                                onClick = { loadPosts(nextPage) },
                                enabled = !postsLoading,
                            ) {
                                Text(if (postsLoading) "加载中…" else "加载更多")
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
    }

    ImageViewerDialog(
        visible = viewAvatar,
        imageUrl = user?.usertx,
        onDismiss = { viewAvatar = false },
    )

    AlertDialog(
        visible = resultMessage != null,
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = { resultMessage = null },
        title = {
            DialogScaledDensity {
                OpaqueDialogWindow()
                Text("提示")
            }
        },
        text = { DialogScaledDensity { Text(resultMessage ?: "", textAlign = TextAlign.Center) } },
        confirmButton = {
            DialogScaledDensity {
                PressableButton(onClick = { resultMessage = null }) {
                    Icon(Icons.Rounded.Check, contentDescription = "确定")
                }
            }
        },
    )
}

@Composable
private fun ProfileHeader(
    data: UserInformationData?,
    onAvatarClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable(onClick = onAvatarClick),
            contentAlignment = Alignment.Center,
        ) {
            NetworkAvatar(
                url = data?.usertx,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = data?.let { it.nickname.ifEmpty { it.username } }.orEmpty(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (data?.vip == true) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "VIP",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            RoundedCornerShape(4.dp),
                        )
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = data?.signature?.takeIf { it.isNotBlank() } ?: "这个人很懒",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        val meta = buildList {
            data?.hierarchy?.takeIf { it.isNotBlank() }?.let { add(it) }
            data?.exp?.let { add("经验 $it") }
            data?.ip_address?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun UserPostCard(post: Post, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = post.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (post.content.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = post.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${post.create_time}  ·  ${post.thumbs}赞  ·  ${post.comment}评论",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
