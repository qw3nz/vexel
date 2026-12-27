package github.qwenz.vexel.ui.projects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.render.appendTo
import github.qwenz.vexel.shapes.ShapeLibrary
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

private val cookieIds = listOf("cookie-4", "cookie-7", "cookie-9", "cookie-12")

private class Cookie(rnd: Random, val size: Float, startX: Float) {
    // настоящее положение (считается каждый кадр)
    var x = startX
    var y = 0f
    var vx = 0f
    var vy = 0f
    var timer = rnd.nextFloat()
    var phase = rnd.nextFloat() * 4f
    var spin = rnd.nextFloat() * 360f
    var spinDir = if (rnd.nextBoolean()) 1f else -1f
    var squash = 0f

    // то, что показывается на экране: обновляется рывками, чтобы 'лагало'
    var sx by mutableFloatStateOf(startX)
    var sy by mutableFloatStateOf(0f)
    var sPhase by mutableFloatStateOf(0f)
    var sRot by mutableFloatStateOf(0f)
    var sSq by mutableFloatStateOf(0f)
}

/**
 * Печеньки-питомцы вместо манулов: прыгают по приложению, на лету перетекают из одной формы-печеньки MD3 в другую
 * и нарочно лагают: картинка обновляется ~7 раз в секунду, а иногда замирает на полсекунды.
 */
@Composable
internal fun CookiePets(count: Int) {
    val density = LocalDensity.current
    val floorPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val morphs = remember { cookieIds.indices.map { ShapeLibrary.morph(cookieIds[it], cookieIds[(it + 1) % cookieIds.size]) } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dp = density.density
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val cookies = remember(count, w) {
            val rnd = Random(System.nanoTime())
            List(count) { i ->
                val s = (54f + rnd.nextFloat() * 26f) * dp
                Cookie(rnd, s, (i + 0.5f) / count * (w - s))
            }
        }
        LaunchedEffect(cookies, w, h) {
            val rnd = Random(System.nanoTime())
            var last = 0L
            var acc = 0f
            var period = 0.14f
            while (true) withFrameNanos { t ->
                if (last != 0L) {
                    val dt = ((t - last) / 1e9f).coerceIn(0.001f, 0.05f)
                    for (c in cookies) {
                        c.phase += dt * 1.1f
                        c.spin += dt * 220f * c.spinDir
                        c.timer -= dt
                        c.squash = (c.squash - dt * 3f).coerceAtLeast(0f)
                        if (c.y > 0.5f || c.vy > 0f) {
                            c.vy -= 2400f * dp * dt
                            c.x += c.vx * dt
                            c.y += c.vy * dt
                            if (c.y <= 0f) {
                                c.y = 0f
                                if (abs(c.vy) > 200f * dp) { c.vy = -c.vy * 0.35f; c.squash = 1f } else c.vy = 0f
                            }
                            if (c.y > h - floorPx - c.size) { c.y = h - floorPx - c.size; c.vy = -abs(c.vy) * 0.3f }
                        } else {
                            c.vx *= (1f - 8f * dt).coerceAtLeast(0f)
                            if (c.timer <= 0f) {
                                c.vy = (520f + rnd.nextFloat() * 420f) * dp
                                c.vx = (rnd.nextFloat() * 2f - 1f) * 300f * dp
                                c.timer = 0.25f + rnd.nextFloat() * 0.9f
                            }
                        }
                        if (c.x < 0f) { c.x = 0f; c.vx = abs(c.vx) }
                        if (c.x > w - c.size) { c.x = w - c.size; c.vx = -abs(c.vx) }
                    }
                    acc += dt
                    if (acc >= period) {
                        acc = 0f
                        // иногда зависаем почти на секунду
                        period = if (rnd.nextFloat() < 0.07f) 0.5f + rnd.nextFloat() * 0.4f else 0.1f + rnd.nextFloat() * 0.1f
                        for (c in cookies) { c.sx = c.x; c.sy = c.y; c.sPhase = c.phase; c.sRot = c.spin; c.sSq = c.squash }
                    }
                }
                last = t
            }
        }
        for (c in cookies) {
            val sizeDp = with(density) { c.size.toDp() }
            Box(
                Modifier
                    .offset { IntOffset(c.sx.roundToInt(), (h - floorPx - c.size - c.sy).roundToInt()) }
                    .size(sizeDp)
                    .pointerInput(c) {
                        detectTapGestures { c.vy = 900f * dp; c.vx = (Random.nextFloat() * 2f - 1f) * 400f * dp }
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val s = size.minDimension
                    val idx = floor(c.sPhase).toInt().let { ((it % morphs.size) + morphs.size) % morphs.size }
                    val p = c.sPhase - floor(c.sPhase)
                    val morph = morphs[idx] ?: return@Canvas
                    val path = morph.asCubics(p).appendTo(Path(), 0f, 0f, s, s)
                    withTransform({
                        scale(1f + 0.3f * c.sSq, 1f - 0.3f * c.sSq, Offset(s / 2f, s))
                        rotate(c.sRot, Offset(s / 2f, s / 2f))
                    }) {
                        drawPath(path, Color(0xFFD9A05B))
                        drawPath(path, Color(0xFF8A5A2B), style = Stroke(s * 0.04f))
                        val chip = Color(0xFF4A2A14)
                        for ((fx, fy) in listOf(0.34f to 0.32f, 0.62f to 0.38f, 0.45f to 0.55f, 0.68f to 0.64f, 0.3f to 0.68f)) {
                            drawCircle(chip, s * 0.06f, Offset(s * fx, s * fy))
                        }
                    }
                }
            }
        }
    }
}
