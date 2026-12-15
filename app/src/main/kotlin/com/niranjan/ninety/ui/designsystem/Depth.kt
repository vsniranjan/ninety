package com.niranjan.ninety.ui.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp

/** A single solid fill per surface. Positive tones lighten and negative tones darken. */
@Composable
internal fun Modifier.neumorphic(
    level: Depth,
    shape: Shape = NinetyDimensions.panel,
    pressed: Boolean = false,
): Modifier {
    val palette = LocalPalette.current
    val target = if (pressed && level != Depth.Flat) Depth.I3 else level
    val tone = if (LocalReducedMotion.current) target.tone else animateFloatAsState(
        target.tone, tween(if (pressed) Motion.instant else Motion.fast, easing = Motion.standard),
        label = "Surface tone"
    ).value
    val endpoint = if (tone < 0f) palette.shadowDark else palette.shadowLight
    return background(lerp(palette.bg, endpoint, kotlin.math.abs(tone)), shape)
}
