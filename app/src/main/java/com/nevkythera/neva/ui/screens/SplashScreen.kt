@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

/**
 * Splash screen that checks server reachability before entering the app.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.compose.ui.window.DialogProperties
import com.nevkythera.neva.api.XiaoQuApi
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.MorphingRingIndicator
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import kotlinx.coroutines.withTimeoutOrNull

private const val CONNECT_TIMEOUT_MS = 15_000L

@Composable
fun SplashScreen(onSuccess: () -> Unit) {
    var failed by remember { mutableStateOf(false) }
    var retryNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(retryNonce) {
        failed = false
        val reachable = withTimeoutOrNull(CONNECT_TIMEOUT_MS) {
            XiaoQuApi.checkConnection().isSuccess
        } ?: false
        if (reachable) {
            onSuccess()
        } else {
            failed = true
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        MorphingRingIndicator(color = MaterialTheme.colorScheme.primary)
    }

    if (failed) {
        AlertDialog(
            visible = true,
            properties = DialogProperties(decorFitsSystemWindows = false),
            onDismissRequest = { retryNonce++ },
            title = {
                DialogScaledDensity {
                    OpaqueDialogWindow()
                    Text("服务器连接超时")
                }
            },
            text = { DialogScaledDensity { Text("请检查网络环境") } },
            dismissButton = {},
            confirmButton = {
                DialogScaledDensity {
                    RetryButton(onRetry = { retryNonce++ })
                }
            },
        )
    }
}

@Composable
private fun RetryButton(onRetry: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cornerSize by animateDpAsState(
        targetValue = if (pressed) 8.dp else 28.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "retryCorner",
    )
    Button(
        onClick = onRetry,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(cornerSize),
    ) {
        Text("重试")
    }
}
