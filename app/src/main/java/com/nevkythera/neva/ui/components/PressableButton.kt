/**
 * Highlight button with a corner-radius press animation and a click pulse.
 */

package com.nevkythera.neva.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonColors
import androidx.wear.compose.material3.ButtonDefaults
import kotlinx.coroutines.launch

private const val PRESSED_CORNER = 8f
private const val REST_CORNER = 28f

/**
 * Wear Button that shrinks its corner radius while pressed and springs it back on release.
 * A click also pulses the corner so a quick tap is still visible.
 * Pass an interactionSource to share press state (e.g. ButtonGroup width animation).
 */
@Composable
fun PressableButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val fallbackSource = remember { MutableInteractionSource() }
    val source = interactionSource ?: fallbackSource
    val isPressed by source.collectIsPressedAsState()
    val corner = remember { Animatable(REST_CORNER) }
    val scope = rememberCoroutineScope()

    // Press shrinks the corner; a release without a click restores it.
    LaunchedEffect(isPressed) {
        if (isPressed) {
            corner.animateTo(
                targetValue = PRESSED_CORNER,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
            )
        } else if (corner.value < REST_CORNER) {
            corner.animateTo(
                targetValue = REST_CORNER,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
    }

    fun pulse() {
        scope.launch {
            corner.snapTo(PRESSED_CORNER)
            corner.animateTo(
                targetValue = REST_CORNER,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
    }

    Button(
        onClick = {
            pulse()
            onClick()
        },
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(corner.value.dp),
        colors = colors,
        interactionSource = source,
        content = content,
    )
}
