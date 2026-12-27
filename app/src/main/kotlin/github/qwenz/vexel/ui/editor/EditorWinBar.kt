package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.ui.common.QwelLogo
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.isDarkUi

/** Высота строки заголовка окна редактора без учёта статус-бара. */
val WinTitleHeight = 36.dp

/**
 * Заголовок окна Windows 11 для редактора: значок, 'проект - Vexel', справа свернуть, развернуть и красный крестик.
 * Свернуть и крестик закрывают редактор (возврат на рабочий стол), развернуть показывает подсказку.
 */
@Composable
fun EditorWinBar(title: String, info: String, onClose: () -> Unit, onMaximize: () -> Unit, modifier: Modifier = Modifier) {
    val dark = isDarkUi()
    val bar = if (dark) Color(0xFF2B2B2B) else Color(0xFFE9E9E9)
    val xp = github.qwenz.vexel.ui.common.WinMode.xp
    val fg = if (xp || dark) Color.White else Color(0xFF1A1A1A)
    Column(
        modifier.fillMaxWidth()
            .then(if (xp) Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF0A5AE8), Color(0xFF3D8DF5), Color(0xFF0A5AE8)))) else Modifier.background(bar))
            .statusBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().height(WinTitleHeight), verticalAlignment = Alignment.CenterVertically) {
            QwelLogo(Modifier.padding(start = 12.dp).size(16.dp))
            Text(
                "$title - Vexel", Modifier.padding(start = 10.dp).weight(1f),
                style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(info, Modifier.padding(end = 10.dp), style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.6f), maxLines = 1)
            Caption(0, fg, onClose)
            Caption(1, fg, onMaximize)
            Caption(2, fg, onClose)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(fg.copy(alpha = 0.12f)))
    }
}

@Composable
private fun Caption(kind: Int, fg: Color, onClick: () -> Unit) {
    val red = kind == 2
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val bg = if (red) Color(0xFFC42B1C) else if (pressed) fg.copy(alpha = 0.12f) else Color.Transparent
    Box(
        Modifier.width(46.dp).fillMaxHeight().background(bg).clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(10.dp)) {
            val c = if (red) Color.White else fg
            val sw = 1.2.dp.toPx()
            when (kind) {
                0 -> drawLine(c, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), sw)
                1 -> drawRect(c, style = Stroke(sw))
                else -> {
                    drawLine(c, Offset.Zero, Offset(size.width, size.height), sw)
                    drawLine(c, Offset(size.width, 0f), Offset(0f, size.height), sw)
                }
            }
        }
    }
}
