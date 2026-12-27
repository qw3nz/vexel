package github.qwenz.vexel.ui.projects

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.ui.common.TikTok
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Слои поверх всего приложения для смешных режимов. Касаний не перехватывают. */
@Composable
fun FunOverlays(controller: AppController) {
    if (TikTok.cold) FloatingFaces()
    if (controller.clawd) FlyingClawds()
    if (controller.win11) WinChaos()
    if (controller.bugs) Cockroaches()
    if (controller.rainbow) RainbowWash()
}

/** Clawd летает по экрану: три копии на разных траекториях, пиксель-арт без сглаживания. */
@Composable
private fun FlyingClawds() {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null) { value = withContext(Dispatchers.IO) { FunAssets.bitmap(ctx, "clawd.png", 256) } }
    val img = bmp ?: return
    val t by rememberInfiniteTransition(label = "clawd").animateFloat(
        0f, 1f, infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart), label = "clawdT",
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val size = 64.dp
        for (i in 0 until 3) {
            val a = (t + i / 3f) * 2f * PI.toFloat()
            val x = maxWidth * (0.5f + 0.42f * sin(a + i)) - size / 2
            val y = maxHeight * (0.5f + 0.40f * sin(2f * a + i * 2f)) - size / 2
            Image(
                img, null, Modifier.offset(x, y).size(size).graphicsLayer { rotationZ = 14f * sin(3f * a) },
                filterQuality = FilterQuality.None,
            )
        }
    }
}

/**
 * 'Радужный приступ': сильная, но плавная радуга. Цвета интерфейса перекрашиваются бегущими радужными полосами
 * (режим Color сохраняет яркость, поэтому всё читается), поверх кружат два цветных пятна. Без мельканий:
 * полный круг цветов за 6 секунд, резких скачков яркости нет. Включается только после предупреждения.
 */
@Composable
private fun RainbowWash() {
    val t by rememberInfiniteTransition(label = "rainbow").animateFloat(
        0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "rainbowT",
    )
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val rad = t * PI.toFloat() / 180f
        // полосы: цвета по кругу, сами полосы медленно качаются
        val bands = List(9) { Color.hsv((t + it * 40f) % 360f, 0.95f, 1f) }
        val sway = sin(rad) * w * 0.15f
        drawRect(
            Brush.linearGradient(bands.map { it.copy(alpha = 0.62f) }, Offset(sway, 0f), Offset(w + sway, h * 0.55f), TileMode.Mirror),
            blendMode = BlendMode.Color,
        )
        // подсветка поверх, чтобы было заметно и на тёмной теме
        val r = size.maxDimension * 0.55f
        val c1 = Offset(w * (0.5f + 0.4f * cos(rad)), h * (0.5f + 0.35f * sin(rad)))
        val c2 = Offset(w * (0.5f - 0.4f * cos(rad)), h * (0.5f - 0.35f * sin(rad)))
        drawCircle(Brush.radialGradient(listOf(Color.hsv((t + 120f) % 360f, 0.9f, 1f).copy(alpha = 0.30f), Color.Transparent), c1, r), r, c1)
        drawCircle(Brush.radialGradient(listOf(Color.hsv((t + 240f) % 360f, 0.9f, 1f).copy(alpha = 0.30f), Color.Transparent), c2, r), r, c2)
    }
}

/** Холодные лица плавают по экрану и трясутся от холода. */
@Composable
private fun FloatingFaces() {
    val t by rememberInfiniteTransition(label = "faces").animateFloat(
        0f, 1f, infiniteRepeatable(tween(20000, easing = LinearEasing), RepeatMode.Restart), label = "facesT",
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val size = 46.dp
        for (i in 0 until 5) {
            val a = (t + i / 5f) * 2f * PI.toFloat()
            val x = maxWidth * (0.5f + 0.44f * sin(a + i * 1.3f)) - size / 2
            val y = maxHeight * (0.5f + 0.44f * cos(2f * a + i)) - size / 2
            FrozenFace(Modifier.offset(x, y).size(size).graphicsLayer { rotationZ = 7f * sin(80f * a + i) })
        }
    }
}

/** Свой рисунок замёрзшего лица: голубой шар, дрожащие зубы решёткой и сосульки. Нарисован в коде. */
@Composable
fun FrozenFace(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val r = s * 0.42f
        val c = Offset(s / 2f, s * 0.46f)
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF9BDDF5), Color(0xFF2E8BD0)), Offset(c.x, c.y - r * 0.4f), r * 1.4f),
            r, c,
        )
        val ink = Color(0xFF173B6B)
        drawOval(ink, Offset(c.x - r * 0.45f, c.y - r * 0.4f), Size(r * 0.26f, r * 0.36f))
        drawOval(ink, Offset(c.x + r * 0.19f, c.y - r * 0.4f), Size(r * 0.26f, r * 0.36f))
        val rim = Color(0xFF2B4A6B)
        val mx = c.x - r * 0.62f
        val my = c.y + r * 0.1f
        val mw = r * 1.24f
        val mh = r * 0.5f
        drawRoundRect(rim, Offset(mx, my), Size(mw, mh), CornerRadius(r * 0.22f))
        val inset = r * 0.05f
        drawRoundRect(Color(0xFFEEF3F6), Offset(mx + inset, my + inset), Size(mw - 2 * inset, mh - 2 * inset), CornerRadius(r * 0.18f))
        val line = r * 0.035f
        for (k in 1..4) drawLine(rim, Offset(mx + mw * k / 5f, my + inset), Offset(mx + mw * k / 5f, my + mh - inset), line)
        drawLine(rim, Offset(mx + inset, my + mh / 2f), Offset(mx + mw - inset, my + mh / 2f), line)
        // сосульки под лицом
        val ice = Color(0xFFDDF2FA)
        for (k in 0..4) {
            val x0 = c.x - r * 0.7f + k * (r * 1.4f / 4f)
            val top = c.y + r * (0.72f + 0.12f * (k % 2))
            val len = r * (0.3f + 0.18f * ((k * 2) % 3))
            val p = Path().apply { moveTo(x0 - r * 0.12f, top); lineTo(x0 + r * 0.12f, top); lineTo(x0, top + len); close() }
            drawPath(p, ice)
        }
    }
}
