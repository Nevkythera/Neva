/**
 * Settings menu screen linking to display, color, account, and about pages.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.SwitchButtonDefaults
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText

@Composable
fun SettingsScreen(
    listState: ScalingLazyListState,
    disableSwipeBack: Boolean,
    onDisableSwipeBackChange: (Boolean) -> Unit,
    onAppColorClick: () -> Unit,
    onDisplaySettingsClick: () -> Unit,
    onDeveloperOptionsClick: () -> Unit,
) {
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
                    ListHeader {
                        Text(
                            text = "外观",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }

                item {
                    Card(
                        onClick = onDisplaySettingsClick,
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = "显示与缩放")
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "显示与缩放",
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }

                item {
                    SwitchButton(
                        checked = disableSwipeBack,
                        onCheckedChange = onDisableSwipeBackChange,
                        label = { Text("禁用手势返回") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = SwitchButtonDefaults.switchButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onSurface,
                            checkedSecondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }

                item {
                    Card(
                        onClick = onAppColorClick,
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = "应用取色")
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "应用取色",
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }

                item {
                    ListHeader {
                        Text(
                            text = "其他",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }

                item {
                    Card(
                        onClick = onDeveloperOptionsClick,
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = "开发人员选项")
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "开发人员选项",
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
