/**
 * Account screen for sign-in, logout, and profile editing.
 */

package com.nevkythera.neva.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import com.nevkythera.neva.ui.components.LocalSquareShape
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.PlaceholderDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.nevaShimmer
import com.nevkythera.neva.api.UserData
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.data.ProfileStore
import com.nevkythera.neva.data.SessionStore
import androidx.compose.ui.window.DialogProperties
import com.nevkythera.neva.ui.components.AlbumPickerDialog
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.ImageViewerDialog
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.components.UserStats
import com.nevkythera.neva.ui.components.readAlbumImageBytes
import kotlinx.coroutines.launch
import com.nevkythera.neva.ui.components.PressableButton

private val ROUND_TOP_PADDING = 36.dp
private val ROUND_BOTTOM_PADDING = 52.dp

@Composable
fun AccountScreen(
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
    profileStore: ProfileStore,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    onMessageClick: () -> Unit,
    onBrowseHistoryClick: () -> Unit,
    onLikedClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val isSquare = LocalSquareShape.current

    // scrollToInitialItem centers index 1 by default; bring the first item to center on entry.
    LaunchedEffect(Unit) {
        listState.scrollToItem(0)
    }

    val context = LocalContext.current

    var avatarUrl by remember { mutableStateOf<String?>(null) }
    var localAvatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var nickname by remember { mutableStateOf("") }
    var userData by remember { mutableStateOf<UserData?>(null) }
    var avatarMenuVisible by remember { mutableStateOf(false) }
    var showAvatarPicker by remember { mutableStateOf(false) }
    var avatarPreviewId by remember { mutableStateOf<Long?>(null) }
    var viewAvatar by remember { mutableStateOf(false) }
    var resultVisible by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf("") }

    var statsLoading by remember { mutableStateOf(true) }
    var statsOverlayMounted by remember { mutableStateOf(true) }
    val statsLoadingAlpha by animateFloatAsState(
        targetValue = if (statsLoading) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "statsLoadingFadeOut",
    )
    LaunchedEffect(statsLoadingAlpha) {
        if (statsLoadingAlpha <= 0f) statsOverlayMounted = false
    }

    var avatarLoading by remember { mutableStateOf(true) }
    var avatarOverlayMounted by remember { mutableStateOf(true) }
    val avatarLoadingAlpha by animateFloatAsState(
        targetValue = if (avatarLoading) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "avatarLoadingFadeOut",
    )
    LaunchedEffect(avatarLoadingAlpha) {
        if (avatarLoadingAlpha <= 0f) avatarOverlayMounted = false
    }

    fun showResult(message: String) {
        resultMessage = message
        resultVisible = true
    }

    fun requestSignIn() {
        val token = sessionStore.token
        if (token == null) {
            showResult("请先登录")
            return
        }
        scope.launch {
            val result = XiaoQuApi.ApiServiceImpl.userSignIn(token = token).getOrNull()
            if (result == null) {
                showResult("签到失败，请检查网络")
                return@launch
            }
            when {
                result.code == 200 -> showResult("签到成功")
                result.code == 400 && result.msg.contains("今天已经签到") -> showResult("今天已经签到了")
                result.code == 401 -> { /* Handled by the global session-expired dialog */ }
                else -> showResult(result.msg.ifEmpty { "签到失败" })
            }
        }
    }

    val avatarBitmap by produceState<ImageBitmap?>(initialValue = null, avatarUrl) {
        val url = avatarUrl
        if (url.isNullOrBlank()) {
            value = null
            return@produceState
        }
        val bytes = XiaoQuApi.downloadImage(url).getOrNull()
        value = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
        avatarLoading = false
    }

    LaunchedEffect(Unit) {
        val token = sessionStore.token
        if (token != null) {
            val resp = XiaoQuApi.ApiServiceImpl.getUserInfo(token = token).getOrNull()
            if (resp != null && resp.code == 1) {
                avatarUrl = resp.data.usertx.ifEmpty { null }
                nickname = resp.data.nickname
                userData = resp.data
            }
        }
        if (avatarUrl.isNullOrBlank()) avatarLoading = false
        statsLoading = false
    }

    fun uploadAvatarBytes(bytes: ByteArray) {
        scope.launch {
            val token = sessionStore.token
            if (token == null) {
                showResult("未登录")
                return@launch
            }
            val result = XiaoQuApi.ApiServiceImpl.uploadAvatar(
                appid = 1, token = token, file = bytes, filename = "avatar.png",
            ).getOrNull()
            if (result?.code == 1) {
                localAvatarBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                showResult("头像上传成功")
            } else {
                showResult("头像上传失败：${result?.msg ?: "未知错误"}")
            }
        }
    }

    fun confirmAvatarSelection(ids: List<Long>) {
        showAvatarPicker = false
        val imageId = ids.firstOrNull() ?: return
        scope.launch {
            val bytes = readAlbumImageBytes(context, imageId)
            if (bytes == null) {
                showResult("读取图片失败，请重试")
                return@launch
            }
            uploadAvatarBytes(bytes)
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
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = if (isSquare) {
                    PaddingValues(top = 20.dp, bottom = 20.dp)
                } else {
                    // Round bezel: keep the first/last item clear of the curved edges.
                    PaddingValues(top = ROUND_TOP_PADDING, bottom = ROUND_BOTTOM_PADDING)
                },
            ) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val avatarSize = 88.dp
                        Box(
                            modifier = Modifier
                                .size(avatarSize)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { avatarMenuVisible = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            val bmp = localAvatarBitmap ?: avatarBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "头像",
                                    modifier = Modifier.matchParentSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = "头像",
                                    modifier = Modifier.size(48.dp),
                                )
                            }

                            if (avatarOverlayMounted && localAvatarBitmap == null) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .alpha(avatarLoadingAlpha)
                                        .nevaShimmer(shape = CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clip(CircleShape)
                                            .background(PlaceholderDefaults.color),
                                    )
                                }
                            }
                        }
                        Text(
                            text = nickname.ifEmpty { sessionStore.username },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = sessionStore.username,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }

                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Card(
                            onClick = { /* Display only, no click action */ },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            UserStats(
                                hierarchy = userData?.hierarchy,
                                exp = userData?.exp,
                                postcount = userData?.postcount,
                                followerscount = userData?.followerscount,
                                fanscount = userData?.fanscount,
                                likecount = userData?.likecount,
                            )
                        }

                        if (statsOverlayMounted) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .alpha(statsLoadingAlpha)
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

                item {
                    PressableButton(
                        onClick = { requestSignIn() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(CardDefaults.Height),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = "签到")
                        Spacer(Modifier.width(6.dp))
                        Text("签到")
                    }
                }

                item {
                    Card(
                        onClick = onMessageClick,
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Notifications, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "消息",
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }

                item {
                    Card(
                        onClick = onBrowseHistoryClick,
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "最近浏览",
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }

                item {
                    Card(
                        onClick = onLikedClick,
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "我点赞的",
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }

                item {
                    PressableButton(
                        onClick = onLogout,
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = "登出账号")
                        Spacer(Modifier.width(6.dp))
                        Text("登出账号")
                    }
                }
            }
        }
    }

    AlertDialog(
        visible = avatarMenuVisible,
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = { avatarMenuVisible = false },
        title = {
            DialogScaledDensity {
                OpaqueDialogWindow()
                Text("头像")
            }
        },
        content = {
            item {
                DialogScaledDensity {
                    PressableButton(
                        onClick = {
                            avatarMenuVisible = false
                            if (avatarUrl.isNullOrBlank()) showResult("暂无头像") else viewAvatar = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("查看头像")
                    }
                }
            }
            item {
                DialogScaledDensity {
                    PressableButton(
                        onClick = {
                            avatarMenuVisible = false
                            showAvatarPicker = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("选择新头像")
                    }
                }
            }
        },
    )

    AlbumPickerDialog(
        visible = showAvatarPicker,
        maxCount = 1,
        onConfirm = { confirmAvatarSelection(it) },
        onPreview = { avatarPreviewId = it },
        onDismiss = { showAvatarPicker = false },
    )

    ImageViewerDialog(
        visible = viewAvatar,
        imageUrl = avatarUrl,
        onDismiss = { viewAvatar = false },
    )

    ImageViewerDialog(
        visible = avatarPreviewId != null,
        imageUrl = null,
        localImageId = avatarPreviewId,
        onDismiss = { avatarPreviewId = null },
    )

    AlertDialog(
        visible = resultVisible,
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = { resultVisible = false },
        title = {
            DialogScaledDensity {
                OpaqueDialogWindow()
                Text("提示")
            }
        },
        text = { DialogScaledDensity { Text(resultMessage, textAlign = TextAlign.Center) } },
        confirmButton = {
            DialogScaledDensity {
                PressableButton(
                    onClick = { resultVisible = false },
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "确定")
                }
            }
        },
    )
}
