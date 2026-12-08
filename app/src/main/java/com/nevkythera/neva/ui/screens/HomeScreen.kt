/**
 * Home screen with navigation entries and a highlighted feature card.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText

@Composable
fun HomeScreen(
    listState: ScalingLazyListState,
    onAccountClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onCommunityClick: () -> Unit,
    onAppPlazaClick: () -> Unit,
    onAboutClick: () -> Unit,
) {
    val features = remember {
        listOf(
            "校园社区",
            "应用广场",
        )
    }
    val accountInteractionSource = remember { MutableInteractionSource() }
    val postInteractionSource = remember { MutableInteractionSource() }
    val accountPressed by accountInteractionSource.collectIsPressedAsState()
    val postPressed by postInteractionSource.collectIsPressedAsState()
    val accountCorner by animateDpAsState(
        targetValue = if (accountPressed) 8.dp else 28.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "accountCorner",
    )
    val postCorner by animateDpAsState(
        targetValue = if (postPressed) 8.dp else 28.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "postCorner",
    )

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
            ) {
                item {
                    ButtonGroup {
                        Button(
                            onClick = { /* 发帖功能待接入 */ },
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(postInteractionSource),
                            shape = RoundedCornerShape(postCorner),
                            interactionSource = postInteractionSource,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                iconColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "发帖")
                            }
                        }
                        Button(
                            onClick = onAccountClick,
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(accountInteractionSource),
                            shape = RoundedCornerShape(accountCorner),
                            interactionSource = accountInteractionSource,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                iconColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = "账户")
                            }
                        }
                    }
                }
                item {
                    Card(
                        onClick = onAboutClick,
                        modifier = Modifier.heightIn(min = CardDefaults.Height),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.DeveloperMode,
                                contentDescription = "开发预览版",
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "开发预览版！",
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Start,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "仅供尝鲜，可以前往关于页获取在线更新",
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Start,
                                    maxLines = Int.MAX_VALUE,
                                )
                            }
                        }
                    }
                }
                items(features) { feature ->
                    Card(
                        onClick = {
                            when (feature) {
                                "校园社区" -> onCommunityClick()
                                "应用广场" -> onAppPlazaClick()
                            }
                        },
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = feature,
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
                item {
                    Card(
                        onClick = onSettingsClick,
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "应用设置")
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "应用设置",
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
                item {
                    Card(
                        onClick = onAboutClick,
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = "关于Neva")
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "关于Neva",
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
            }
        }
    }
}
