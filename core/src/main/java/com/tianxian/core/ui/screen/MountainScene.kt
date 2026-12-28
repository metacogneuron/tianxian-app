package com.tianxian.core.ui.screen

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import com.tianxian.core.ui.theme.Theme
import com.tianxian.core.ui.theme.over
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

private const val SCENE_W = 360f
private const val SCENE_H = 372f

private class Peak(val x: Float, val height: Float, val width: Float)

private class Ridge(val base: Float, val swell: Float, val seed: Float, val peaks: List<Peak>,
                    val tint: Float, val fadeStop: Float) {
    fun y(x: Float): Float {
        val roll = 0.5f * sin(x / 61f + seed) + 0.3f * sin(x / 27f + seed * 2.3f) +
            0.13f * sin(x / 11f + seed * 4f) + 0.05f * sin(x / 5f + seed)
        val rise = peaks.sumOf { (it.height * exp(-(abs(x - it.x) / it.width).pow(1.35f))).toDouble() }.toFloat()
        return base - swell * roll - rise
    }
}

private val RIDGES = listOf(
    Ridge(212f, 24f, 1f, listOf(Peak(66f, 44f, 40f), Peak(330f, 70f, 46f)), 0.24f, 0.5f),
    Ridge(232f, 20f, 3.1f, listOf(Peak(272f, 112f, 56f), Peak(150f, 34f, 40f)), 0.42f, 0.75f),
    Ridge(300f, 20f, 5.2f, listOf(Peak(20f, 34f, 60f), Peak(345f, 46f, 50f)), 0.62f, 1f),
)

private val REALM_STEPS = listOf(
    Offset(40f, 300f), Offset(92f, 288f), Offset(146f, 276f), Offset(196f, 254f), Offset(244f, 244f),
    Offset(288f, 230f), Offset(250f, 208f), Offset(286f, 190f), Offset(272f, 158f),
)

private fun trail(steps: List<Offset>) = Path().apply {
    steps.forEachIndexed { i, p ->
        if (i == 0) moveTo(p.x, p.y) else {
            val from = steps[i - 1]
            quadraticTo(from.x + (p.x - from.x) * 0.2f, p.y + 2f, p.x, p.y)
        }
    }
}

private fun DrawScope.mist(center: Offset, radius: Float, color: Color) {
    scale(1f, 0.16f, pivot = center) {
        drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center, radius), radius, center)
    }
}

@Composable
fun MountainScene(realmIndex: Int, modifier: Modifier = Modifier) {
    val x = Theme.x
    val drift = rememberInfiniteTransition(label = "mist").animateFloat(
        -26f, 26f, infiniteRepeatable(tween(26_000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift")

    Spacer(modifier.drawWithCache {
        val sky = Brush.verticalGradient(
            0f to x.bg, 0.62f to x.gold.over(0.30f, x.bg), 1f to x.bg, startY = 0f, endY = SCENE_H)
        val sun = Offset(308f, 74f)
        val sunGlow = Brush.radialGradient(listOf(x.gold.copy(alpha = 0.5f), Color.Transparent), sun, 78f)
        val ridges = RIDGES.map { ridge ->
            var top = SCENE_H
            val path = Path().apply {
                moveTo(-10f, SCENE_H)
                var px = -10f
                while (px <= SCENE_W + 10f) {
                    val py = ridge.y(px)
                    top = minOf(top, py)
                    lineTo(px, py)
                    px += 4f
                }
                lineTo(SCENE_W + 10f, SCENE_H)
                close()
            }
            path to Brush.verticalGradient(
                0f to x.jadeDeep.over(ridge.tint, x.bg),
                ridge.fadeStop to x.jadeDeep.over(ridge.tint * 0.35f, x.bg),
                startY = top, endY = SCENE_H)
        }
        val ground = Brush.verticalGradient(listOf(x.bg.copy(alpha = 0f), x.bg), startY = 262f, endY = SCENE_H)
        val mistColor = x.gold.over(0.28f, x.text).copy(alpha = 0.20f)
        val here = REALM_STEPS[realmIndex.coerceIn(REALM_STEPS.indices)]
        val hereGlow = Brush.radialGradient(listOf(x.gold.copy(alpha = 0.55f), Color.Transparent), here, 24f)
        val wholeTrail = trail(REALM_STEPS)
        val climbed = trail(REALM_STEPS.take(realmIndex + 1))
        val dash = PathEffect.dashPathEffect(floatArrayOf(2f, 5f))

        onDrawBehind {
            scale(size.width / SCENE_W, size.height / SCENE_H, pivot = Offset.Zero) {
                val scene = Size(SCENE_W, SCENE_H)
                drawRect(sky, size = scene)
                drawCircle(sunGlow, 78f, sun)
                drawCircle(x.gold.copy(alpha = 0.85f), 21f, sun)
                drawPath(ridges[0].first, ridges[0].second)
                mist(Offset(110f + drift.value, 236f), 150f, mistColor)
                drawPath(ridges[1].first, ridges[1].second)
                mist(Offset(240f - drift.value, 300f), 170f, mistColor)
                drawPath(ridges[2].first, ridges[2].second)
                drawRect(ground, topLeft = Offset(0f, 262f), size = scene.copy(height = SCENE_H - 262f))

                drawPath(wholeTrail, x.text.copy(alpha = 0.32f), style = Stroke(1.6f, cap = StrokeCap.Round, pathEffect = dash))
                drawPath(climbed, x.gold, style = Stroke(2.6f, cap = StrokeCap.Round))
                REALM_STEPS.forEachIndexed { i, p ->
                    when {
                        i < realmIndex -> drawCircle(x.gold, 4.5f, p)
                        i == realmIndex -> {
                            drawCircle(hereGlow, 24f, p)
                            drawCircle(x.text, 8f, p)
                            drawCircle(x.cinnabar, 6f, p)
                        }
                        else -> {
                            drawCircle(x.text.copy(alpha = 0.6f), 3.9f, p)
                            drawCircle(x.bg2, 2.9f, p)
                        }
                    }
                }
            }
        }
    })
}
