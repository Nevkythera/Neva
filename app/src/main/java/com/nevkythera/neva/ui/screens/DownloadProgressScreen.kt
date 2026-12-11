/**
 * Full-screen download progress page with a 270-degree edge-hugging progress ring.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.util.DownloadBus
import com.nevkythera.neva.ui.components.PressableButton

private const val START_ANGLE = 135f
private const val SWEEP_ANGLE = 270f

@Composable
fun DownloadProgressScreen(
    listState: ScalingLazyListState,
    onBack: () -> Unit,
) {
    val state by DownloadBus.state.collectAsState()
    val phase = state.phase
    val progress = state.progress.coerceIn(0, 100)
    val fraction = progress / 100f

    AppScaffold(timeText = { ShapeAwareTimeText() }) {
        Box(modifier = Modifier.fillMaxSize()) {
            CircularProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxSize(),
                startAngle = START_ANGLE,
                endAngle = START_ANGLE + SWEEP_ANGLE,
            )

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                when (phase) {
                    is DownloadBus.Phase.Downloading,
                    is DownloadBus.Phase.Installing,
                    is DownloadBus.Phase.Idle,
                    -> ProgressCenter(progress = progress, installing = phase is DownloadBus.Phase.Installing)

                    is DownloadBus.Phase.Done -> ResultCenter(
                        title = "安装完成",
                        subtitle = state.appName,
                        onBack = onBack,
                    )

                    is DownloadBus.Phase.Failed -> ResultCenter(
                        title = "下载失败",
                        subtitle = phase.message,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressCenter(progress: Int, installing: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$progress%",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (installing) "安装中…" else "下载中",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultCenter(title: String, subtitle: String, onBack: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 24.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        Spacer(Modifier.height(12.dp))
        PressableButton(onClick = onBack) { Text("返回") }
    }
}
