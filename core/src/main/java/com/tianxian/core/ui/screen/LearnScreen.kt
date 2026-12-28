package com.tianxian.core.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush as GradientBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianxian.core.di.AppGraph
import com.tianxian.core.ui.theme.KaiSC
import com.tianxian.core.ui.theme.Theme
import com.tianxian.core.ui.theme.over
import com.tianxian.core.ui.theme.panel

private val PLAQUE = 78.dp
private val STEP = 138.dp

@Composable
fun LearnScreen(graph: AppGraph, onOpen: (String) -> Unit) {
    val x = Theme.x
    val radicalsStarted = remember { graph.settings.radicalsCultivated() > 0 }
    val wordsStarted = remember { graph.settings.trackWordsCultivated() > 0 }

    Column(Modifier.fillMaxSize().background(x.bg).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(22.dp))
        Text("Curriculum", fontFamily = KaiSC, fontSize = 32.sp, color = x.text)
        Text("From zero to reading native novels", color = x.textSoft, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))

        Column(Modifier.fillMaxWidth().drawBehind {
            val half = PLAQUE.toPx() / 2
            val step = STEP.toPx()
            val left = half
            val right = size.width - half
            fun bend(from: Offset, to: Offset) = Path().apply {
                moveTo(from.x, from.y)
                cubicTo(from.x, from.y + step * 0.62f, to.x, to.y - step * 0.62f, to.x, to.y)
            }
            val first = bend(Offset(left, half), Offset(right, half + step))
            val second = bend(Offset(right, half + step), Offset(left, half + step * 2))
            val road = Stroke(13.dp.toPx(), cap = StrokeCap.Round)
            drawPath(first, x.line, style = road)
            drawPath(second, x.line, style = road)
            val steps = Stroke(3.dp.toPx(), cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.5.dp.toPx(), 9.dp.toPx())))
            if (radicalsStarted) drawPath(first, x.gold, style = steps)
            if (wordsStarted) drawPath(second, x.gold, style = steps)
        }) {
            Station("拼", "Pinyin & Tones", "The sound system. Start here.", x.gold, false) { onOpen("learn/pinyin") }
            Station("部", "Radicals", "The 214 building blocks: shape, meaning and sound", x.cinnabar, true) { onOpen("learn/radicals") }
            Station("级", "Vocabulary by Level", "Groups of 20, each sealed by a trial", x.jade, false) { onOpen("learn/levels") }
        }

        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SideStudy("写", "Handwriting", "Stroke order and tracing", x.gold, Modifier.weight(1f)) { onOpen("learn/writing") }
            SideStudy("修", "Cultivation", "Your rank and genre words", x.cinnabar, Modifier.weight(1f)) { onOpen("learn/cultivation") }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Station(glyph: String, title: String, subtitle: String, accent: Color, onRight: Boolean, onClick: () -> Unit) {
    val x = Theme.x
    Box(Modifier.fillMaxWidth().height(STEP), contentAlignment = Alignment.TopStart) {
        Row(Modifier.fillMaxWidth().clickable { onClick() }, verticalAlignment = Alignment.CenterVertically) {
            val plaque = @Composable {
                Box(Modifier.size(PLAQUE).shadow(8.dp, CircleShape).clip(CircleShape)
                    .background(GradientBrush.linearGradient(listOf(accent.over(0.30f, x.surface2), x.surface))),
                    contentAlignment = Alignment.Center) {
                    Text(glyph, fontFamily = KaiSC, fontSize = 38.sp, color = accent)
                }
            }
            val words = @Composable { modifier: Modifier, align: TextAlign ->
                Column(modifier.padding(horizontal = 15.dp)) {
                    Text(title, fontFamily = KaiSC, fontSize = 20.sp, color = x.text, textAlign = align, modifier = Modifier.fillMaxWidth())
                    Text(subtitle, color = x.textSoft, fontSize = 13.sp, lineHeight = 18.sp, textAlign = align, modifier = Modifier.fillMaxWidth())
                }
            }
            if (onRight) { words(Modifier.weight(1f), TextAlign.End); plaque() }
            else { plaque(); words(Modifier.weight(1f), TextAlign.Start) }
        }
    }
}

@Composable
private fun SideStudy(glyph: String, title: String, subtitle: String, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val x = Theme.x
    Column(modifier.fillMaxHeight().panel(x, 20.dp).clickable { onClick() }.padding(15.dp)) {
        Text(title, fontFamily = KaiSC, fontSize = 20.sp, color = x.text)
        Text(subtitle, color = x.textSoft, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.weight(1f))
        Text(glyph, fontFamily = KaiSC, fontSize = 46.sp, color = accent, modifier = Modifier.align(Alignment.End))
    }
}
