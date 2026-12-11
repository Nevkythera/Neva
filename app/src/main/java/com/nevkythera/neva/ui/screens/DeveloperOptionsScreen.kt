/**
 * Developer options screen, including the loading-indicator size setting.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import com.nevkythera.neva.ui.components.LocalSquareShape
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import com.nevkythera.neva.ui.components.DialogScaledDensity
import com.nevkythera.neva.ui.components.MorphingRingIndicator
import com.nevkythera.neva.ui.components.OpaqueDialogWindow
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText

private val ROUND_TOP_PADDING = 36.dp
private val ROUND_BOTTOM_PADDING = 52.dp

@Composable
fun DeveloperOptionsScreen(
    listState: ScalingLazyListState,
    onAlbumPickerClick: () -> Unit,
) {
    val isSquare = LocalSquareShape.current

    var showRingTest by remember { mutableStateOf(false) }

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
                contentPadding = if (isSquare) {
                    PaddingValues(top = 20.dp, bottom = 20.dp)
                } else {
                    // Round bezel: keep the first/last item clear of the curved edges.
                    PaddingValues(top = ROUND_TOP_PADDING, bottom = ROUND_BOTTOM_PADDING)
                },
            ) {
                item {
                    ListHeader {
                        Text("开发人员选项", style = MaterialTheme.typography.titleSmall)
                    }
                }

                item {
                    Card(
                        onClick = { showRingTest = true },
                        modifier = Modifier.height(CardDefaults.Height),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "变形圆环指示器测试")
                            Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "变形圆环指示器",
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                    }

                    item {
                        Card(
                            onClick = onAlbumPickerClick,
                            modifier = Modifier.height(CardDefaults.Height),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = "相册选择器测试")
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "相册选择器",
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                    }
                }
            }
    }

    AlertDialog(
        visible = showRingTest,
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = { showRingTest = false },
        title = {
            DialogScaledDensity {
                OpaqueDialogWindow()
                Text("变形圆环指示器")
            }
        },
        content = {
            item {
                DialogScaledDensity {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        RingSizeRow(label = "24dp", diameter = 24.dp)
                        Spacer(Modifier.height(10.dp))
                        RingSizeRow(label = "48dp", diameter = 48.dp)
                        Spacer(Modifier.height(10.dp))
                        RingSizeRow(label = "72dp", diameter = 72.dp)
                    }
                }
            }
        },
    )
}

@Composable
private fun RingSizeRow(label: String, diameter: Dp) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        MorphingRingIndicator(
            color = MaterialTheme.colorScheme.primary,
            diameter = diameter,
        )
    }
}
