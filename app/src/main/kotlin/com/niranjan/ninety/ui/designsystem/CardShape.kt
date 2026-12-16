package com.niranjan.ninety.ui.designsystem

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** A continuous corner starts bending gradually before reaching the nominal radius. */
internal object CardShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val width = size.width
        val height = size.height
        val reach = minOf(with(density) { RadiusTokens.card.toPx() } * 1.5f, size.minDimension / 2)
        // Both controls lie on the straight edge, so curvature starts at zero.
        // Mirror the curve at the diagonal with a shared 45-degree tangent.
        val a = reach * .68f
        val b = reach * .44f
        val mid = b / 2
        return Outline.Generic(Path().apply {
            moveTo(reach, 0f)
            lineTo(width - reach, 0f)
            cubicTo(width - a, 0f, width - b, 0f, width - mid, mid)
            cubicTo(width, b, width, a, width, reach)
            lineTo(width, height - reach)
            cubicTo(width, height - a, width, height - b, width - mid, height - mid)
            cubicTo(width - b, height, width - a, height, width - reach, height)
            lineTo(reach, height)
            cubicTo(a, height, b, height, mid, height - mid)
            cubicTo(0f, height - b, 0f, height - a, 0f, height - reach)
            lineTo(0f, reach)
            cubicTo(0f, a, 0f, b, mid, mid)
            cubicTo(b, 0f, a, 0f, reach, 0f)
            close()
        })
    }
}
