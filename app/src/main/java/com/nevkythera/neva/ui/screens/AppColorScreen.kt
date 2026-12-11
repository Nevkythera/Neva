/**
 * Screen for choosing the custom accent color swatch.
 */

package com.nevkythera.neva.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import com.nevkythera.neva.ui.components.LocalSquareShape
import com.nevkythera.neva.ui.components.ShapeAwareScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.SwitchButtonDefaults
import androidx.wear.compose.material3.Text
import com.nevkythera.neva.ui.components.ShapeAwareScrollIndicator
import com.nevkythera.neva.ui.components.ShapeAwareTimeText
import com.nevkythera.neva.ui.theme.AppColorPalette

private val ROUND_TOP_PADDING = 36.dp
private val ROUND_BOTTOM_PADDING = 52.dp

@Composable
fun AppColorScreen(
    listState: ScalingLazyListState,
    followSystem: Boolean,
    selectedIndex: Int,
    onFollowSystemChange: (Boolean) -> Unit,
    onSelectedIndexChange: (Int) -> Unit,
    onBack: () -> Unit,
) {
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
                contentPadding = if (isSquare) {
                    PaddingValues(top = 20.dp, bottom = 20.dp)
                } else {
                    // Round bezel: keep the first/last item clear of the curved edges.
                    PaddingValues(top = ROUND_TOP_PADDING, bottom = ROUND_BOTTOM_PADDING)
                },
            ) {
                item {
                    SwitchButton(
                        checked = followSystem,
                        onCheckedChange = onFollowSystemChange,
                        icon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                        label = { Text("跟随系统取色") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = SwitchButtonDefaults.switchButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                            checkedSecondaryContentColor = MaterialTheme.colorScheme.onPrimary,
                            checkedIconColor = MaterialTheme.colorScheme.onPrimary,
                            checkedThumbColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedTrackBorderColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }

                items(
                    items = AppColorPalette.colors.withIndex().chunked(3),
                    key = { row -> row.first().index },
                ) { row ->
                    Card(
                        onClick = { /* Color swatch handles its own click */ },
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SWATCH_GAP),
                        ) {
                            row.forEach { (index, color) ->
                                val selected = !followSystem && index == selectedIndex
                                ColorSwatch(
                                    color = color,
                                    selected = selected,
                                    enabled = !followSystem,
                                    onClick = { onSelectedIndexChange(index) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    color: Color,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val corner by animateDpAsState(
        targetValue = if (selected) SELECTED_CORNER else UNSELECTED_CORNER,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "swatchCorner",
    )
    val shape = RoundedCornerShape(corner)
    val displayColor = if (enabled) color else lerp(color, DISABLED_MIX_COLOR, DISABLED_MIX_AMOUNT)
    val checkColor = if (enabled) CHECK_MARK_COLOR else CHECK_MARK_COLOR_DISABLED
    Box(
        modifier = modifier
            .height(SWATCH_SIZE)
            .clip(shape)
            .background(displayColor)
            .then(
                if (selected) {
                    Modifier.border(BORDER_WIDTH, Color.White.copy(alpha = if (enabled) 1f else DISABLED_BORDER_ALPHA), shape)
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = checkColor,
            )
        }
    }
}

private val CHECK_MARK_COLOR = Color(0xFF1A1A1A)
private val CHECK_MARK_COLOR_DISABLED = Color(0xFF8A8A8A)
private val SWATCH_SIZE = 48.dp
private val SWATCH_GAP = 8.dp
private val BORDER_WIDTH = 2.dp
private val UNSELECTED_CORNER = 24.dp
private val SELECTED_CORNER = 12.dp
private val DISABLED_MIX_COLOR = Color(0xFF303030)
private const val DISABLED_MIX_AMOUNT = 0.65f
private const val DISABLED_BORDER_ALPHA = 0.4f
