package com.kyant.shapes

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** 正胶囊形状：圆角 = min(宽,高)/2，替代 io.github.kyant0:shapes 库 */
class Capsule : CornerBasedShape(
    topStart = CornerSize(1000.dp),
    topEnd = CornerSize(1000.dp),
    bottomEnd = CornerSize(1000.dp),
    bottomStart = CornerSize(1000.dp)
) {
    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize
    ): CornerBasedShape = this

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection
    ): Outline {
        val radius = minOf(size.width, size.height) / 2f
        val cornerRadius = CornerRadius(radius, radius)
        return Outline.Rounded(
            RoundRect(
                rect = Rect(0f, 0f, size.width, size.height),
                cornerRadius = cornerRadius
            )
        )
    }
}
