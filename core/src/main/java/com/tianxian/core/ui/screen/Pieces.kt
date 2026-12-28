package com.tianxian.core.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush as GradientBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianxian.core.ui.theme.KaiSC
import com.tianxian.core.ui.theme.Theme
import com.tianxian.core.ui.theme.displayFont
import com.tianxian.core.ui.theme.over
import com.tianxian.core.ui.theme.panel

@Composable
fun SpeakButton(size: Dp = 24.dp, onClick: () -> Unit) {
    Icon(Icons.AutoMirrored.Outlined.VolumeUp, "Listen", tint = Theme.x.jade,
        modifier = Modifier.clip(CircleShape).clickable { onClick() }.padding(6.dp).size(size))
}

@Composable
fun Chevron() {
    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Theme.x.textFaint, modifier = Modifier.size(24.dp))
}

@Composable
fun BackLink(label: String, onClick: () -> Unit) {
    val x = Theme.x
    Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(vertical = 8.dp).padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = x.gold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = x.gold, fontSize = 14.sp)
    }
}

@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val x = Theme.x
    Box(modifier.panel(x, 24.dp, x.cinnabar).clickable(enabled = enabled) { onClick() }
        .padding(horizontal = 22.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun ProgressTrack(progress: Float, modifier: Modifier = Modifier) {
    val x = Theme.x
    Box(modifier.height(6.dp).clip(CircleShape).background(x.line.over(0.7f, x.bg))) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape)
            .background(GradientBrush.horizontalGradient(listOf(x.jadeDeep, x.jade))))
    }
}

@Composable
fun PracticeGrid(char: String, size: Dp, modifier: Modifier = Modifier) {
    val x = Theme.x
    val rule = x.cinnabar
    Box(modifier.size(size).background(x.surface2).drawBehind {
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
        val c = center
        drawLine(rule.copy(alpha = 0.38f), Offset(0f, c.y), Offset(this.size.width, c.y), 1.dp.toPx(), pathEffect = dash)
        drawLine(rule.copy(alpha = 0.38f), Offset(c.x, 0f), Offset(c.x, this.size.height), 1.dp.toPx(), pathEffect = dash)
        drawRect(rule.copy(alpha = 0.5f), style = Stroke(1.5.dp.toPx()))
    }, contentAlignment = Alignment.Center) {
        Text(char, fontFamily = KaiSC, fontSize = (size.value * 0.72f).sp, lineHeight = (size.value * 0.8f).sp, color = x.text)
    }
}

private val CLOTHS = listOf(
    Color(0xFF3D5A52), Color(0xFF7D3527), Color(0xFF3A4A6B), Color(0xFF6D5426), Color(0xFF54405E), Color(0xFF4A5230),
)
private val THREAD = Color(0xFFF4E8C4)
private val SLIP = Color(0xFFF3E8CE)
private val SLIP_INK = Color(0xFF2B2419)

@Composable
fun BookCover(title: String, width: Dp, modifier: Modifier = Modifier) {
    val cloth = CLOTHS[Math.floorMod(title.hashCode(), CLOTHS.size)]
    val shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 6.dp, bottomEnd = 6.dp)
    Box(modifier.size(width, width * 1.42f).shadow(7.dp, shape).clip(shape)
        .background(GradientBrush.linearGradient(listOf(cloth, Color.Black.over(0.22f, cloth))))
        .drawBehind {
            val spine = size.width * 0.15f
            drawLine(THREAD.copy(alpha = 0.45f), Offset(spine, 0f), Offset(spine, size.height), 1.dp.toPx())
            for (i in 1..5) {
                val y = size.height * i / 6f
                drawLine(THREAD.copy(alpha = 0.6f), Offset(0f, y), Offset(spine, y), 1.2.dp.toPx())
            }
        }) {
        val han = title.filter { it.code in 0x4E00..0x9FFF }
        val slip = Modifier.align(Alignment.TopEnd).padding(top = width * 0.11f, end = width * 0.12f).background(SLIP)
        if (han.isNotEmpty()) {
            Column(slip.padding(horizontal = width * 0.05f, vertical = width * 0.07f),
                horizontalAlignment = Alignment.CenterHorizontally) {
                han.take(5).forEach { c ->
                    Text(c.toString(), fontFamily = KaiSC, color = SLIP_INK,
                        fontSize = (width.value * 0.19f).sp, lineHeight = (width.value * 0.215f).sp)
                }
            }
        } else {
            Text(title, fontFamily = displayFont(title), color = SLIP_INK, fontSize = (width.value * 0.115f).sp,
                lineHeight = (width.value * 0.15f).sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
                modifier = slip.width(width * 0.62f).padding(width * 0.05f))
        }
    }
}
