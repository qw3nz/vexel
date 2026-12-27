package github.qwenz.vexel.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Пасхалки: салют и синий экран смерти. Запускаются из настроек (тапы по логотипу), из терминала и при включении Нового года. */
object Eggs {
    var fireworksAt by mutableLongStateOf(0L)
    var bsod by mutableStateOf(false)

    fun fireworks() { fireworksAt = System.currentTimeMillis() }
}

@Composable
fun EggOverlays() {
    if (Eggs.bsod) Bsod { Eggs.bsod = false }
    val at = Eggs.fireworksAt
    if (at != 0L) Fireworks(at)
    // в режиме Windows редкий синий экран случается сам, как положено
    if (WinMode.on) LaunchedEffect(Unit) {
        while (true) { delay((150_000L..400_000L).random()); if (!Eggs.bsod) Eggs.bsod = true }
    }
}

private class Burst(val delayMs: Long, val cx: Float, val cy: Float, val hue: Float)

@Composable
private fun Fireworks(at: Long) {
    var now by remember(at) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(at) {
        while (System.currentTimeMillis() - at < 7000L) androidx.compose.runtime.withFrameNanos { now = System.currentTimeMillis() }
        if (Eggs.fireworksAt == at) Eggs.fireworksAt = 0L
    }
    val bursts = remember(at) {
        val r = Random(at)
        List(10) { Burst(it * 550L + r.nextInt(200), 0.15f + r.nextFloat() * 0.7f, 0.12f + r.nextFloat() * 0.4f, r.nextFloat() * 360f) }
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val t = now - at
            for (b in bursts) {
                val tau = (t - b.delayMs) / 1000f
                if (tau < 0f || tau > 1.8f) continue
                val a = (1f - tau / 1.8f).coerceIn(0f, 1f)
                for (i in 0 until 36) {
                    val ang = i / 36f * 2f * PI.toFloat()
                    val sp = (120f + (i % 3) * 40f) * density
                    val x = b.cx * size.width + cos(ang) * sp * tau
                    val y = b.cy * size.height + sin(ang) * sp * tau + 90f * density * tau * tau
                    drawCircle(Color.hsv(b.hue, 0.8f, 1f).copy(alpha = a), 3f * density * (1f - tau / 2.5f), Offset(x, y))
                }
            }
        }
    }
}

/** Синий экран Windows 10 с грустным смайликом, счётчиком процентов и QR-кодом. Тап закрывает. */
@Composable
private fun Bsod(onDone: () -> Unit) {
    var pct by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (pct < 100) { delay(45L + (0..60).random()); pct = (pct + (1..3).random()).coerceAtMost(100) }
        delay(900)
        onDone()
    }
    val white = Color.White
    val qr = remember { val r = Random(7); List(21 * 21) { r.nextBoolean() } }
    Box(Modifier.fillMaxSize().background(Color(0xFF0078D7)).pointerInput(Unit) { detectTapGestures { onDone() } }) {
        Column(Modifier.statusBarsPadding().padding(horizontal = 32.dp, vertical = 24.dp)) {
            Text(":(", color = white, fontSize = 96.sp)
            Spacer(Modifier.height(16.dp))
            Text("На вашем ПК возникла проблема, и его необходимо перезагрузить. Мы лишь собираем некоторые сведения об ошибке, а затем будет выполнена перезагрузка.", color = white, fontSize = 18.sp)
            Spacer(Modifier.height(16.dp))
            Text("$pct% завершено", color = white, fontSize = 22.sp)
            Spacer(Modifier.height(24.dp))
            Row {
                Canvas(Modifier.size(84.dp).background(white)) {
                    val c = size.width / 21f
                    for (i in 0 until 21 * 21) {
                        val x = i % 21; val y = i / 21
                        val finder = (x < 7 && y < 7) || (x > 13 && y < 7) || (x < 7 && y > 13)
                        if (finder) continue
                        if (qr[i]) drawRect(Color(0xFF0078D7), Offset(x * c, y * c), Size(c, c))
                    }
                    for ((fx, fy) in listOf(0 to 0, 14 to 0, 0 to 14)) {
                        drawRect(Color(0xFF0078D7), Offset(fx * c, fy * c), Size(7 * c, 7 * c))
                        drawRect(white, Offset((fx + 1) * c, (fy + 1) * c), Size(5 * c, 5 * c))
                        drawRect(Color(0xFF0078D7), Offset((fx + 2) * c, (fy + 2) * c), Size(3 * c, 3 * c))
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Дополнительные сведения об этой проблеме и возможных способах ее решения см. на странице vexel.local/stopcode", color = white, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Если вам потребуется обратиться в службу поддержки, сообщите им эту информацию:", color = white, fontSize = 12.sp)
                    Text("Код остановки: VEXEL_TAPPED_TOO_MUCH", color = white, fontSize = 12.sp)
                }
            }
        }
    }
}
