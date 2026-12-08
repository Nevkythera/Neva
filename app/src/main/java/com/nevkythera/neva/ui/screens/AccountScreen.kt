/**
 * Account screen for sign-in, logout, and profile editing.
 */

package com.nevkythera.neva.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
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
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.InputCard
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import kotlinx.coroutines.launch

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

    var avatarUrl by remember { mutableStateOf<String?>(null) }
    var nickname by remember { mutableStateOf("") }
    var userData by remember { mutableStateOf<UserData?>(null) }
    var avatarUrlVisible by remember { mutableStateOf(false) }
    var avatarUrlInput by remember { mutableStateOf("") }
    var resultVisible by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf("") }

    val signInInteraction = remember { MutableInteractionSource() }
    val logoutInteraction = remember { MutableInteractionSource() }
    val uploadInteraction = remember { MutableInteractionSource() }
    val confirmInteraction = remember { MutableInteractionSource() }
    val signInPressed by signInInteraction.collectIsPressedAsState()
    val logoutPressed by logoutInteraction.collectIsPressedAsState()
    val uploadPressed by uploadInteraction.collectIsPressedAsState()
    val confirmPressed by confirmInteraction.collectIsPressedAsState()
    val buttonSpring = spring<androidx.compose.ui.unit.Dp>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow,
    )
    val signInCorner by animateDpAsState(
        targetValue = if (signInPressed) 8.dp else 28.dp,
        animationSpec = buttonSpring,
        label = "signInCorner",
    )
    val logoutCorner by animateDpAsState(
        targetValue = if (logoutPressed) 8.dp else 28.dp,
        animationSpec = buttonSpring,
        label = "logoutCorner",
    )
    val uploadCorner by animateDpAsState(
        targetValue = if (uploadPressed) 8.dp else 28.dp,
        animationSpec = buttonSpring,
        label = "uploadCorner",
    )
    val confirmCorner by animateDpAsState(
        targetValue = if (confirmPressed) 8.dp else 28.dp,
        animationSpec = buttonSpring,
        label = "confirmCorner",
    )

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
                result.code == 401 -> { /* 全局失效 dialog 已处理，不重复弹窗 */ }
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

    fun changeAvatar(rawUrl: String) {
        avatarUrlVisible = false
        val url = rawUrl.trim()
        if (url.isEmpty()) return
        scope.launch {
            val bytes = XiaoQuApi.downloadImage(url).getOrNull()
            if (bytes == null) {
                showResult("头像下载失败，请检查链接")
                return@launch
            }
            val token = sessionStore.token
            if (token == null) {
                showResult("未登录")
                return@launch
            }
            val result = XiaoQuApi.ApiServiceImpl.uploadAvatar(
                appid = 1, token = token, file = bytes, filename = "avatar.png",
            ).getOrNull()
            if (result?.code == 1) {
                avatarUrl = url
                showResult("头像上传成功")
            } else {
                showResult("头像上传失败：${result?.msg ?: "未知错误"}")
            }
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
                contentPadding = PaddingValues(top = 20.dp, bottom = 20.dp),
                autoCentering = null,
            ) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            val avatarSize = 88.dp
                            Box(
                                modifier = Modifier
                                    .size(avatarSize)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                val bmp = avatarBitmap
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

                                if (avatarOverlayMounted) {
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
                            FilledIconButton(
                                onClick = { avatarUrlVisible = true },
                                modifier = Modifier.size(36.dp),
                                shapes = IconButtonDefaults.animatedShapes(),
                            ) {
                                Icon(
                                    Icons.Rounded.PhotoCamera,
                                    contentDescription = "更换头像",
                                    modifier = Modifier.size(18.dp),
                                )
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
                            onClick = { /* 纯展示，无需点击 */ },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            StatsRows(data = userData)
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
                    Button(
                        onClick = { requestSignIn() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(CardDefaults.Height),
                        shape = RoundedCornerShape(signInCorner),
                        interactionSource = signInInteraction,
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
                    Button(
                        onClick = onLogout,
                        shape = RoundedCornerShape(logoutCorner),
                        interactionSource = logoutInteraction,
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
        visible = avatarUrlVisible,
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = { avatarUrlVisible = false },
        title = {
            DialogScaledDensity {
                OpaqueDialogWindow()
                Text("更换头像")
            }
        },
        text = {
            DialogScaledDensity {
                InputCard(
                    value = avatarUrlInput,
                    onValueChange = { avatarUrlInput = it },
                    placeholder = "输入图片 URL",
                )
            }
        },
        confirmButton = {
            DialogScaledDensity {
                Button(
                    onClick = { changeAvatar(avatarUrlInput) },
                    enabled = avatarUrlInput.isNotBlank(),
                    shape = RoundedCornerShape(uploadCorner),
                    interactionSource = uploadInteraction,
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = "上传")
                }
            }
        },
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
                Button(
                    onClick = { resultVisible = false },
                    shape = RoundedCornerShape(confirmCorner),
                    interactionSource = confirmInteraction,
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "确定")
                }
            }
        },
    )
}

@Composable
private fun RowScope.StatCell(label: String, value: String) {
    Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatsRows(data: UserData?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            StatCell(label = "等级", value = data?.hierarchy?.ifEmpty { "-" } ?: "-")
            StatDivider()
            StatCell(label = "经验", value = formatCount(data?.exp?.toLong()))
            StatDivider()
            StatCell(label = "帖子", value = formatCount(data?.postcount?.toLongOrNull()))
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            StatCell(label = "关注", value = formatCount(data?.followerscount?.toLongOrNull()))
            StatDivider()
            StatCell(label = "粉丝", value = formatCount(data?.fanscount?.toLongOrNull()))
            StatDivider()
            StatCell(label = "获赞", value = formatCount(data?.likecount?.toLongOrNull()))
        }
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(32.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

private fun formatCount(value: Long?): String {
    val n = value ?: return "-"
    return when {
        n >= 1_000_000 -> "${n / 1_000_000}M"
        n >= 10_000 -> "${n / 1_000}k"
        else -> n.toString()
    }
}
