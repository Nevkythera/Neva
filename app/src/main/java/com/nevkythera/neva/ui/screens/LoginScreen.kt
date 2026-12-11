@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

/**
 * Login screen that submits credentials and surfaces errors.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import com.nevkythera.neva.ui.components.LocalSquareShape
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.api.LoginApi
import com.nevkythera.neva.data.SessionStore
import androidx.compose.ui.window.DialogProperties
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.InputCard
import com.nevkythera.neva.ui.components.MorphingRingIndicator
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import kotlinx.coroutines.launch
import com.nevkythera.neva.ui.components.PressableButton

private val ROUND_TOP_PADDING = 36.dp
private val ROUND_BOTTOM_PADDING = 52.dp

@Composable
fun LoginScreen(
    listState: ScalingLazyListState,
    sessionStore: SessionStore,
    onLoginSuccess: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val isSquare = LocalSquareShape.current
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var dialogVisible by remember { mutableStateOf(false) }

    fun showError(message: String) {
        errorMessage = message
        dialogVisible = true
    }

    fun dismissError() {
        dialogVisible = false
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (loading) 0.72f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "loginScrim",
    )

    fun doLogin() {
        if (username.isBlank() || password.isBlank()) {
            showError("请输入账号和密码")
            return
        }
        if (loading) return
        loading = true
        scope.launch {
            val result = LoginApi.login(
                username = username.trim(),
                password = password,
                device = sessionStore.deviceId,
            )
            loading = false
            when (result) {
                is LoginApi.Result.Success -> {
                    sessionStore.saveLogin(result.token, result.userId, result.username)
                    onLoginSuccess()
                }
                is LoginApi.Result.Failure -> {
                    showError(result.message)
                }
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
                    contentPadding = if (isSquare) {
                        PaddingValues(top = 20.dp, bottom = 20.dp)
                    } else {
                        // Round bezel: keep the first/last item clear of the curved edges.
                        PaddingValues(top = ROUND_TOP_PADDING, bottom = ROUND_BOTTOM_PADDING)
                    },
                ) {
                    item {
                        Text(
                            text = "登录账号",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    item {
                        InputCard(
                            value = username,
                            onValueChange = { username = it },
                            placeholder = "账号名",
                            enabled = !loading,
                            keyboardType = KeyboardType.Text,
                        )
                    }
                    item {
                        InputCard(
                            value = password,
                            onValueChange = { password = it },
                            placeholder = "密码",
                            enabled = !loading,
                            keyboardType = KeyboardType.Password,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailing = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                    )
                                }
                            },
                        )
                    }
                    item {
                        FilledIconButton(
                            onClick = { doLogin() },
                            enabled = !loading,
                            shapes = IconButtonDefaults.animatedShapes(),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "登录",
                            )
                        }
                    }
                }
            }
        }

        if (scrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = scrimAlpha)),
            )
        }

        if (loading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                MorphingRingIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        AlertDialog(
            visible = dialogVisible,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { dismissError() },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text("登录失败")
                }
            },
            text = { DialogScaledDensity { Text(errorMessage ?: "") } },
            confirmButton = {
                DialogScaledDensity {
                    PressableButton(onClick = { dismissError() }) {
                        Icon(Icons.Rounded.Check, contentDescription = "确定")
                    }
                }
            },
        )
    }
}
