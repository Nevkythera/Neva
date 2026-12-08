/**
 * ScalingLazyColumn wrapper with an optional flat (no-scaling) mode and auto-centering control.
 */

package com.nevkythera.neva.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyColumnDefaults
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.ScalingLazyListState

val LocalFlatList = compositionLocalOf { false }

@Composable
fun ShapeAwareScalingLazyColumn(
    state: ScalingLazyListState,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(4.dp, Alignment.Top),
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp),
    autoCentering: AutoCenteringParams? = AutoCenteringParams(),
    content: ScalingLazyListScope.() -> Unit,
) {
    ScalingLazyColumn(
        state = state,
        modifier = modifier,
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = verticalArrangement,
        contentPadding = contentPadding,
        scalingParams = if (LocalFlatList.current) FLAT_SCALING_PARAMS else ScalingLazyColumnDefaults.scalingParams(),
        autoCentering = autoCentering,
        content = content,
    )
}

private val FLAT_SCALING_PARAMS = ScalingLazyColumnDefaults.scalingParams(
    edgeScale = 1f,
    edgeAlpha = 1f,
)
