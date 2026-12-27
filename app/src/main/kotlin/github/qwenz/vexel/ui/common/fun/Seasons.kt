package github.qwenz.vexel.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.sin

/** Сезонные и 'дистрибутивные' темы. Флаги читаются из темы приложения и из [SeasonOverlays]. */
object Seasons {
    var linux by mutableStateOf(false)
    var newYear by mutableStateOf(false)
    var terminal by mutableStateOf(false)

    /** Настройки новогодней темы: снег, гирлянда, мигание, густота снега (0 - редкий, 1 - обычный, 2 - метель), цвета лампочек (0 - разноцветные, 1 - тёплые, 2 - холодные). */
    var nySnow by mutableStateOf(true)
    var nyGarland by mutableStateOf(true)
    var nyBlink by mutableStateOf(true)
    var nySnowAmount by mutableStateOf(1)
    var nyPalette by mutableStateOf(0)

    /** Сколько дней до ближайшего 1 января. */
    fun daysToNewYear(): Int {
        val now = Calendar.getInstance()
        val ny = Calendar.getInstance().apply {
            set(now.get(Calendar.YEAR) + 1, Calendar.JANUARY, 1, 0, 0, 0)
        }
        return ((ny.timeInMillis - now.timeInMillis) / 86_400_000L).toInt().coerceAtLeast(0)
    }
}

private fun frac(x: Float) = x - kotlin.math.floor(x)

/** Слои поверх приложения: панель Waybar в зоне статус-бара (Arch) и гирлянда со снегом (Новый год). Касаний не перехватывают. */
@Composable
fun SeasonOverlays() {
    if (Seasons.newYear) NewYearLayer()
    if (Seasons.terminal) { TerminalBar(); Scanlines() } else if (Seasons.linux) LinuxBar()
}

/** Строка состояния терминала OpenBSD в зоне статус-бара: ядро по очереди, приглашение и мигающий курсор. */
@Composable
private fun TerminalBar() {
    var tick by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) { delay(500); tick += 1f } }
    val lines = listOf("OpenBSD 7.6 (GENERIC.MP) #0", "login: root", "ksh: no job control", "pf: enabled")
    val green = Color(0xFF33FF66)
    Row(
        Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Color(0xF2000000)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(lines[(tick.toInt() / 8) % lines.size], color = green, fontSize = 11.sp, maxLines = 1)
        Box(Modifier.weight(1f))
        Text("vexel# " + if (tick.toInt() % 2 == 0) "_" else " ", color = green, fontSize = 11.sp, maxLines = 1)
    }
}

/** Горизонтальные линии ЭЛТ-монитора поверх всего. */
@Composable
private fun Scanlines() {
    Canvas(Modifier.fillMaxSize()) {
        val step = 3f * density
        var y = 0f
        while (y < size.height) {
            drawRect(Color.Black.copy(alpha = 0.10f), Offset(0f, y), androidx.compose.ui.geometry.Size(size.width, density))
            y += step
        }
    }
}

private fun archLogo(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.5f, 0f)
    cubicTo(w * 0.57f, h * 0.24f, w * 0.72f, h * 0.55f, w, h)
    cubicTo(w * 0.84f, h * 0.93f, w * 0.72f, h * 0.88f, w * 0.62f, h * 0.84f)
    cubicTo(w * 0.56f, h * 0.76f, w * 0.52f, h * 0.7f, w * 0.5f, h * 0.62f)
    cubicTo(w * 0.48f, h * 0.7f, w * 0.44f, h * 0.76f, w * 0.38f, h * 0.84f)
    cubicTo(w * 0.28f, h * 0.88f, w * 0.16f, h * 0.93f, 0f, h)
    cubicTo(w * 0.28f, h * 0.55f, w * 0.43f, h * 0.24f, w * 0.5f, 0f)
    close()
}

/** Панель Waybar с Hyprland в зоне статус-бара: логотип Arch, рабочие столы, часы и сменяющиеся фразы про Arch. Плюс логотип-водяной знак внизу. */
@Composable
private fun LinuxBar() {
    val time by produceState("") {
        while (true) { value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()); delay(1000) }
    }
    var n by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) { delay(2500); n += 1f } }
    val phrases = listOf("i use arch btw", "pacman -Syu", "btw i use arch", "yay -S vexel", "archlinux 6.12.1-arch1-1", "I use Arch BTW", "no, it never breaks")
    val fg = Color(0xFFCDD6F4)
    val blue = Color(0xFF1793D1)
    Canvas(Modifier.fillMaxSize()) {
        val w = 140f * density
        val h = 160f * density
        translate(size.width - w - 12f * density, size.height - h - 90f * density) {
            drawPath(archLogo(w, h), blue.copy(alpha = 0.10f))
        }
    }
    Row(
        Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Color(0xF2111B27)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.padding(end = 8.dp).size(10.dp, 11.dp)) { drawPath(archLogo(size.width, size.height), blue) }
        for (i in 1..5) {
            Text(
                "$i", Modifier.padding(end = 8.dp), color = if (i == 1) blue else fg.copy(alpha = 0.45f), fontSize = 11.sp, maxLines = 1,
            )
        }
        Box(Modifier.weight(1f)) {
            Text(time, Modifier.align(Alignment.Center), color = fg, fontSize = 11.sp, maxLines = 1)
        }
        Text(phrases[n.toInt() % phrases.size], color = blue, fontSize = 10.sp, maxLines = 1)
    }
}

/** Гирлянда вдоль верхнего края с мигающими лампочками и падающий снег. */
@Composable
private fun NewYearLayer() {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) androidx.compose.runtime.withFrameNanos { t = it / 1_000_000_000f }
    }
    val bulbs = when (Seasons.nyPalette) {
        1 -> listOf(Color(0xFFFFB340), Color(0xFFFFD60A), Color(0xFFFF8A3D), Color(0xFFFFE08A))
        2 -> listOf(Color(0xFF64D2FF), Color(0xFF0A84FF), Color(0xFFBFE9FF), Color(0xFF5E5CE6))
        else -> listOf(Color(0xFFFF3B30), Color(0xFFFFD60A), Color(0xFF34C759), Color(0xFF0A84FF))
    }
    val snowOn = Seasons.nySnow
    val garlandOn = Seasons.nyGarland
    val blink = Seasons.nyBlink
    val flakes = when (Seasons.nySnowAmount) { 0 -> 28; 2 -> 150; else -> 70 }
    Canvas(Modifier.fillMaxSize()) {
        val d = density
        // снег
        if (snowOn) for (i in 0 until flakes) {
            val sp = (22f + (i % 5) * 11f) * d
            val x = frac(i * 0.6180339f) * size.width + sin(t * 0.7f + i) * 14f * d
            val y = (i * 53f * d + t * sp) % (size.height + 20f * d) - 10f * d
            drawCircle(Color.White.copy(alpha = 0.85f), (1.5f + (i % 3)) * d, Offset(x, y))
        }
        // гирлянда
        if (!garlandOn) return@Canvas
        val step = 40f * d
        val n = (size.width / step).toInt() + 1
        val sag = 16f * d
        val wire = Path().apply { moveTo(0f, 0f) }
        for (k in 0 until n) {
            val x0 = k * step
            wire.quadraticTo(x0 + step / 2f, sag * 2f, x0 + step, 0f)
        }
        drawPath(wire, Color(0xFF1B3B1B), style = Stroke(1.6f * d))
        for (k in 0 until n) {
            val x0 = k * step
            for (j in 0 until 3) {
                val u = 0.2f + j * 0.3f
                val px = (1 - u) * (1 - u) * x0 + 2 * (1 - u) * u * (x0 + step / 2f) + u * u * (x0 + step)
                val py = 2 * (1 - u) * u * sag * 2f
                val idx = k * 3 + j
                val a = if (blink) 0.45f + 0.55f * (sin(t * 3f + idx * 1.7f) * 0.5f + 0.5f) else 0.95f
                val c = bulbs[idx % bulbs.size]
                drawCircle(c.copy(alpha = 0.25f * a), 9f * d, Offset(px, py + 6f * d))
                drawCircle(c.copy(alpha = a), 3.6f * d, Offset(px, py + 5f * d))
                drawRect(Color(0xFF263826), Offset(px - 1.6f * d, py), androidx.compose.ui.geometry.Size(3.2f * d, 2.4f * d))
            }
        }
    }
}
