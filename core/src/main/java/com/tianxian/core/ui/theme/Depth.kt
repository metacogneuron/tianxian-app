package com.tianxian.core.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush as GradientBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val XColors.isDark: Boolean get() = bg.luminance() < 0.5f

private val XColors.lift: Color get() = if (isDark) Color(0x1FFFF0CD) else Color(0xBFFFFFFF)

private val XColors.shade: Color get() = if (isDark) Color.Black else text

fun Color.over(share: Float, base: Color): Color = copy(alpha = share).compositeOver(base)

private fun XColors.fillFor(color: Color): GradientBrush = GradientBrush.verticalGradient(
    when (color) {
        cinnabar -> listOf(cinnabar, cinnabarDeep)
        surface, surface2 -> listOf(surface2, surface)
        else -> listOf(color, color)
    }
)

fun Modifier.panel(x: XColors, radius: Dp, color: Color = x.surface, elevation: Dp = 5.dp): Modifier =
    panel(x, radius, x.fillFor(color), elevation)

fun Modifier.panel(x: XColors, radius: Dp, fill: GradientBrush, elevation: Dp = 5.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return shadow(elevation, shape, ambientColor = x.shade, spotColor = x.shade)
        .clip(shape)
        .background(fill)
        .border(1.dp, GradientBrush.verticalGradient(listOf(x.lift, Color.Transparent)), shape)
}

fun Modifier.tile(x: XColors, radius: Dp, color: Color = x.surface2): Modifier {
    val shape = RoundedCornerShape(radius)
    return clip(shape)
        .background(color)
        .border(1.dp, GradientBrush.verticalGradient(listOf(x.lift, Color.Transparent)), shape)
}
