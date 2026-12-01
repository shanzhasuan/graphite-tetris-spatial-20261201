package com.example.graphitetetris.p12d60101.content

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import java.util.Locale

internal object ArcadeColors {
    private fun p3(r: Float, g: Float, b: Float) = Color(r, g, b, colorSpace = ColorSpaces.DisplayP3)
    val ink = p3(.95118f, .96039f, .97837f)
    val muted = p3(.70899f, .75500f, .79889f)
    val key = p3(.21837f, .27250f, .32042f)
    val primary = p3(.71228f, .93713f, .86945f)
    val primaryInk = p3(.09181f, .14713f, .13017f)
    val warning = p3(.91888f, .69031f, .58702f)
    val panel = p3(.11070f, .15526f, .17768f)
    val grid = p3(.17267f, .22932f, .26279f)
    val panelLight = Color(0xFF26383F)
    val panelBorder = Color(0xFF597078)
    val divider = Color(0xFF435861)
    val socket = Color(0xFF121F26)
    val socketBorder = Color(0xFF465F6B)
}

internal fun Shape.tint() = when (this) {
    Shape.I -> Color(0xFF64DCEB)
    Shape.O -> Color(0xFFF6D274)
    Shape.T -> Color(0xFFD498ED)
    Shape.S -> Color(0xFF8AD5AD)
    Shape.Z -> Color(0xFFEB8790)
    Shape.J -> Color(0xFF83A8EF)
    Shape.L -> Color(0xFFF3AC76)
}

@Composable
internal fun GamePanel(state: GameState, act: (Action) -> Unit) {
    val panel = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxSize().testTag("game-panel").clip(panel)
            .background(Brush.linearGradient(listOf(ArcadeColors.panelLight, ArcadeColors.panel)))
            .border(1.dp, ArcadeColors.panelBorder, panel).padding(23.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("离线单人", style = PicoTheme.typography.labelLarge, color = ArcadeColors.muted, letterSpacing = .1f.sp)
            Text("俄罗斯方块", style = PicoTheme.typography.displayLarge, color = ArcadeColors.ink, maxLines = 1)
        }
        Scoreboard(state)
        NextPiece(state.next)
        Session(state, act)
    }
}

@Composable
private fun Scoreboard(state: GameState) {
    Column(Modifier.fillMaxWidth().testTag("readouts")) {
        Rule()
        Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Metric("分数", state.score, PicoTheme.typography.displayLarge, Modifier.weight(1.25f), "score")
                Metric("最高分", state.best, PicoTheme.typography.titleLarge, Modifier.weight(1f), "best")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Metric("消行", state.lines.toLong(), PicoTheme.typography.headlineLarge, Modifier.weight(1.25f), "lines")
                Metric("等级", state.level.toLong(), PicoTheme.typography.headlineLarge, Modifier.weight(1f), "level")
            }
        }
        Rule()
    }
}

@Composable
private fun Metric(label: String, value: Long, style: TextStyle, modifier: Modifier, id: String) {
    val full = remember(value) { String.format(Locale.CHINA, "%,d", value) }
    var fit by remember(value) { mutableIntStateOf(0) }
    val smaller = listOf(style.fontSize, minOf(style.fontSize.value, 24f).sp, minOf(style.fontSize.value, 16f).sp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = PicoTheme.typography.labelLarge, color = ArcadeColors.muted)
        Box(Modifier.fillMaxWidth().height(with(LocalDensity.current) { style.lineHeight.toDp() })) {
            Text(
                if (fit < 3) full else if (value >= 100_000_000) "${value / 100_000_000}亿" else "${value / 10_000}万",
                modifier = Modifier.fillMaxWidth().testTag(id).semantics { contentDescription = "$label：$full" },
                style = style.copy(fontFeatureSettings = "'tnum'"), color = ArcadeColors.ink,
                fontSize = smaller[fit.coerceAtMost(2)], maxLines = 1, softWrap = false,
                onTextLayout = { if (it.didOverflowWidth && fit < 3) fit++ },
            )
        }
    }
}

@Composable
private fun Rule() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(ArcadeColors.divider))

@Composable
private fun NextPiece(shape: Shape?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("下一块", style = PicoTheme.typography.titleMedium, color = ArcadeColors.ink)
        val corner = RoundedCornerShape(10.dp)
        Box(
            Modifier.size(126.dp, 58.dp).testTag("next-shape")
                .semantics { contentDescription = "下一块：${shape?.name ?: "无"}" }
                .background(ArcadeColors.socket, corner).border(1.dp, ArcadeColors.socketBorder, corner),
            contentAlignment = Alignment.Center,
        ) {
            if (shape == null) Text("—", color = ArcadeColors.muted)
            else Canvas(Modifier.fillMaxSize()) {
                val gap = 17.dp.toPx()
                val left = shape.cells.minOf { it.x }
                val top = shape.cells.minOf { it.y }
                val w = shape.cells.maxOf { it.x } - left + 1
                val h = shape.cells.maxOf { it.y } - top + 1
                shape.cells.forEach {
                    drawTile(shape.tint(), Offset(center.x + (it.x - left - w / 2f) * gap,
                        center.y + (it.y - top - h / 2f) * gap), 16.dp.toPx())
                }
            }
        }
    }
}

@Composable
private fun Session(state: GameState, act: (Action) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Rule()
        Spacer(Modifier.height(5.dp))
        when (state.phase) {
            Phase.Ready -> {
                Text("填满一行即可消除。", style = PicoTheme.typography.titleMedium, color = ArcadeColors.ink)
                Hint("指向按钮，按扳机确认。使用面板按钮移动、下移或旋转方块。")
                Spacer(Modifier.height(1.dp))
                Key("开始游戏", "start", Action.Start, act, Modifier.fillMaxWidth(), primary = true)
            }
            Phase.Playing -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        if (state.saveFailed) SaveWarning() else Hint("指向按钮，按扳机确认")
                    }
                    Key("暂停", "pause", Action.Pause, act)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Key("左移", "left", Action.Left, act, Modifier.weight(1f))
                    Key("右移", "right", Action.Right, act, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Key("下移", "down", Action.Down, act, Modifier.weight(1f))
                    Key("旋转", "rotate", Action.Rotate, act, Modifier.weight(1f))
                }
            }
            Phase.Paused -> {
                Status("已暂停")
                Hint("当前方块和进度已保留。")
                Spacer(Modifier.height(1.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Key("结束本局", "abandon", Action.Abandon, act, Modifier.weight(1f))
                    Key("继续游戏", "resume", Action.Resume, act, Modifier.weight(1f), primary = true)
                }
            }
            Phase.Confirm -> {
                Status("结束本局？")
                Hint("本局进度将清空，最高分会保留。")
                Spacer(Modifier.height(1.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Key("结束本局", "confirm-abandon", Action.ConfirmAbandon, act, Modifier.weight(1f), warning = true)
                    Key("取消", "cancel-abandon", Action.CancelAbandon, act, Modifier.weight(1f), primary = true)
                }
            }
            Phase.Ended -> {
                Status("游戏结束")
                Hint(if (state.record) "顶部没有空间放下新方块。已刷新最高分！" else "顶部没有空间放下新方块。")
                Spacer(Modifier.height(1.dp))
                Key("再玩一局", "retry", Action.Retry, act, Modifier.fillMaxWidth(), primary = true)
            }
        }
        if (state.saveFailed && state.phase != Phase.Playing) SaveWarning()
    }
}

@Composable
private fun SaveWarning() = Text("最高分未能保存",
    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    style = PicoTheme.typography.labelLarge, color = ArcadeColors.warning)

@Composable
private fun Hint(text: String) = Text(text, style = PicoTheme.typography.bodyLargeMultiline, color = ArcadeColors.muted)

@Composable
private fun Status(text: String) = Text(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    style = PicoTheme.typography.headlineLarge, color = ArcadeColors.ink)

@Composable
private fun Key(label: String, id: String, action: Action, act: (Action) -> Unit,
    modifier: Modifier = Modifier, primary: Boolean = false, warning: Boolean = false) {
    Button(
        onClick = { act(action) }, modifier = modifier.testTag(id), size = ButtonDefaults.Regular,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (warning) ArcadeColors.warning else if (primary) ArcadeColors.primary else ArcadeColors.key,
            contentColor = if (warning || primary) ArcadeColors.primaryInk else ArcadeColors.ink,
        ),
    ) { Text(label, maxLines = 1) }
}

internal fun DrawScope.drawTile(tint: Color, at: Offset, side: Float) {
    val radius = CornerRadius(side / 8)
    drawRoundRect(Brush.linearGradient(listOf(Color.White.copy(alpha = .36f).compositeOver(tint), tint,
        Color.Black.copy(alpha = .28f).compositeOver(tint)), at, at + Offset(side * .4f, side)), at, Size(side, side), radius)
}

private fun Color.compositeOver(base: Color): Color = Color(
    red * alpha + base.red * (1 - alpha), green * alpha + base.green * (1 - alpha), blue * alpha + base.blue * (1 - alpha),
)
