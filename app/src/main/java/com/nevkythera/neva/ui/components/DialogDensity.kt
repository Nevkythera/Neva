/**
 * Scaled-density composition locals and wrapper so dialogs honor the app's display scaling.
 */

package com.nevkythera.neva.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

val LocalNevaDensity = compositionLocalOf<Density> { Density(1f, 1f) }

val LocalShowStatusBar = compositionLocalOf { true }

@Composable
fun DialogScaledDensity(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides LocalNevaDensity.current) {
        content()
    }
}
