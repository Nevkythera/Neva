/**
 * Display settings: screen-shape override and display-scale slider.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Slider as M3Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import com.nevkythera.neva.ui.components.SquareEdgeButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.SwitchButtonDefaults
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.LocalSquareShape
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.theme.NevaM3Theme

@Composable
fun DisplaySettingsScreen(
    listState: ScalingLazyListState,
    displayScale: Float,
    onDisplayScaleChange: (Float) -> Unit,
    showStatusBar: Boolean,
    onShowStatusBarChange: (Boolean) -> Unit,
    screenShape: Int,
    onScreenShapeChange: (Int) -> Unit,
    flatList: Boolean,
    onFlatListChange: (Boolean) -> Unit,
) {
    var shapeChooserVisible by remember { mutableStateOf(false) }
    val isSquare = LocalSquareShape.current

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
                            text = "显示与缩放",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }

                item {
                    SwitchButton(
                        checked = showStatusBar,
                        onCheckedChange = onShowStatusBarChange,
                        icon = { Icon(Icons.Rounded.Visibility, contentDescription = null) },
                        label = { Text("显示状态栏") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = SwitchButtonDefaults.switchButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onSurface,
                            checkedSecondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }

                item {
                    Card(onClick = { /* Slider handles its own interaction */ }) {
                        var sliderValue by remember(displayScale) {
                            mutableFloatStateOf(displayScale)
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "显示大小调节",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "%.2f".format(sliderValue),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            NevaM3Theme {
                                M3Slider(
                                    value = sliderValue,
                                    onValueChange = { sliderValue = it },
                                    onValueChangeFinished = { onDisplayScaleChange(sliderValue) },
                                    valueRange = MIN_SCALE..MAX_SCALE,
                                    steps = INTERMEDIATE_STEPS,
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        onClick = { shapeChooserVisible = true },
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Watch, contentDescription = "屏幕形状")
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "屏幕形状",
                                style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }

                if (isSquare) {
                    item {
                        SwitchButton(
                            checked = flatList,
                            onCheckedChange = onFlatListChange,
                            label = { Text("滚动容器平铺") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = SwitchButtonDefaults.switchButtonColors(
                                checkedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                checkedContentColor = MaterialTheme.colorScheme.onSurface,
                                checkedSecondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        }
    }

    AlertDialog(
        visible = shapeChooserVisible,
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = { shapeChooserVisible = false },
        edgeButton = {
            DialogScaledDensity {
                SquareEdgeButton(onClick = { shapeChooserVisible = false }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                }
            }
        },
        title = {
            DialogScaledDensity {
                OpaqueDialogWindow()
                Text("屏幕形状")
            }
        },
        content = {
            items(items = SHAPE_OPTIONS) { option ->
                DialogScaledDensity {
                    val selected = screenShape == option.first
                    Card(
                        onClick = {
                            onScreenShapeChange(option.first)
                            shapeChooserVisible = false
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = option.second,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                            }
                        }
                    }
                }
            }
        },
    )
}

private val SHAPE_OPTIONS = listOf(
    0 to "跟随系统",
    1 to "圆屏",
    2 to "方屏",
)

private const val MIN_SCALE = 0.5f
private const val MAX_SCALE = 1.5f
private const val INTERMEDIATE_STEPS = 9
