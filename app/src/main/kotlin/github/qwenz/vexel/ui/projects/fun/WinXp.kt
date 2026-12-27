package github.qwenz.vexel.ui.projects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.ui.common.ProjectThumb
import github.qwenz.vexel.ui.common.QwelLogo
import github.qwenz.vexel.ui.common.Text

/** Windows XP: обои 'Безмятежность' (синее небо, облака, зелёный холм), синяя панель задач с зелёной кнопкой 'пуск' и меню 'Пуск' в два цвета. */
@Composable
internal fun Bliss(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF1B63D6), Color(0xFF5FA3EE), Color(0xFFBBDDF8)), 0f, h * 0.65f))
        fun cloud(cx: Float, cy: Float, r: Float) {
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f), Color.Transparent), Offset(cx, cy), r), r, Offset(cx, cy))
        }
        for ((cx, cy, r) in listOf(Triple(0.22f, 0.16f, 0.22f), Triple(0.34f, 0.2f, 0.17f), Triple(0.72f, 0.1f, 0.2f), Triple(0.85f, 0.25f, 0.16f), Triple(0.55f, 0.32f, 0.14f))) {
            cloud(cx * w, cy * h, r * w)
        }
        val hill = Path().apply {
            moveTo(0f, h * 0.74f)
            cubicTo(w * 0.22f, h * 0.55f, w * 0.62f, h * 0.6f, w, h * 0.48f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(hill, Brush.verticalGradient(listOf(Color(0xFF86D23A), Color(0xFF3F8F15), Color(0xFF2A6A0D)), h * 0.5f, h))
    }
}

@Composable
private fun XpFlag(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val q = size.minDimension / 2f - 1f
        drawRect(Color(0xFFF25022), Offset(0f, 0f), Size(q, q))
        drawRect(Color(0xFF7FBA00), Offset(q + 2f, 0f), Size(q, q))
        drawRect(Color(0xFF00A4EF), Offset(0f, q + 2f), Size(q, q))
        drawRect(Color(0xFFFFB900), Offset(q + 2f, q + 2f), Size(q, q))
    }
}

/** Панель задач XP: синяя, на всю ширину, слева зелёная 'пуск', справа голубой трей с часами. */
@Composable
internal fun BoxScope.XpTaskbar(time: String, count: Int, startOpen: Boolean, onStart: () -> Unit, onProjects: () -> Unit, onClock: () -> Unit) {
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xE63F8CF3), Color(0xE6245EDC), Color(0xE61941A5)))),
    ) {
        // глянцевый блик в верхней половине, как у стеклянных панелей
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.04f), Color.Transparent))))
        Row(Modifier.navigationBarsPadding().height(36.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.fillMaxHeight().clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                    .background(Brush.verticalGradient(if (startOpen) listOf(Color(0xFF2B7A1E), Color(0xFF3E9B2C)) else listOf(Color(0xFF5CBB48), Color(0xFF2E8B1F), Color(0xFF3E9B2C))))
                    .clickable(onClick = onStart).padding(start = 12.dp, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                XpFlag(Modifier.size(18.dp))
                Text("пуск", Modifier.padding(start = 6.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = Color.White)
            }
            Box(
                Modifier.padding(start = 10.dp).height(26.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF1E4FC4)).clickable(onClick = onProjects).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Проекты ($count)", fontSize = 12.sp, color = Color.White, maxLines = 1) }
            Box(Modifier.weight(1f))
            Box(
                Modifier.fillMaxHeight().background(Brush.verticalGradient(listOf(Color(0xFF1AA0F0), Color(0xFF0F8AE8)))).clickable(onClick = onClock).padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text(time, fontSize = 12.sp, color = Color.White, maxLines = 1) }
        }
    }
}

/** Меню 'Пуск' XP: синяя шапка с именем, белое поле с проектами, голубая нижняя полоса с кнопками. */
@Composable
internal fun BoxScope.XpStart(
    projects: List<Project>, version: Int,
    onOpen: (Project) -> Unit, onSettings: () -> Unit, onShutdown: () -> Unit, onDismiss: () -> Unit,
) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } })
    val shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
    Column(
        Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(bottom = 36.dp).width(300.dp)
            .clip(shape).border(2.dp, Color(0xFF0A3FA8), shape).background(Color(0xF2FFFFFF)),
    ) {
        Row(
            Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xEB1D5FD8), Color(0xEB4B8CF0)))).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.3f), Color.Transparent))).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(Color.White).border(2.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                QwelLogo(Modifier.size(30.dp))
            }
            Text("Vexel v$version", Modifier.padding(start = 10.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (projects.isEmpty()) Text("Нет проектов", fontSize = 13.sp, color = Color(0xFF222222))
            for (p in projects.take(7)) Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).clickable { onOpen(p) }.padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFE8EEF8))) { ProjectThumb(p, inset = 2.dp, persist = true) }
                Text(p.name, Modifier.padding(start = 8.dp), fontSize = 13.sp, color = Color(0xFF222222), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF4B8CF0), Color(0xFF1D5FD8)))).padding(8.dp),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Параметры", Modifier.clip(RoundedCornerShape(3.dp)).clickable(onClick = onSettings).padding(horizontal = 10.dp, vertical = 6.dp), fontSize = 12.sp, color = Color.White)
            Text(
                "Завершение работы", Modifier.padding(start = 6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFE0543A)).clickable(onClick = onShutdown).padding(horizontal = 10.dp, vertical = 6.dp),
                fontSize = 12.sp, color = Color.White,
            )
        }
    }
}
