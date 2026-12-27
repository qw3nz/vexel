package github.qwenz.vexel.ui.projects

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import github.qwenz.vexel.render.appendTo
import github.qwenz.vexel.shapes.ShapeLibrary
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Откусанные тараканами места. Общий список: тараканы добавляют, [bugBites] вырезает дыры из интерфейса. */
internal object BugBites {
    class Bite(val x: Float, val y: Float, val r: Float, val born: Long)

    /** Через сколько миллисекунд откус зарастает (последние 2,5 с дыра плавно уменьшается). */
    const val LIFE = 22000L

    val list = mutableStateListOf<Bite>()

    /** Время кадра в мс (обновляет цикл тараканов), нужно, чтобы дыры росли и зарастали. */
    var now by mutableLongStateOf(0L)

    fun add(x: Float, y: Float, r: Float, t: Long) {
        list.add(Bite(x, y, r, t))
        if (list.size > 36) list.removeAt(0)
    }
}

private val biteIds = listOf("cookie-9", "cookie-7", "cookie-12", "cookie-4")
private val bitePaths: List<Path> by lazy { biteIds.mapNotNull { ShapeLibrary.get(it) }.map { it.cubics.appendTo(Path(), 0f, 0f, 1f, 1f) } }

/**
 * Модификатор для самого приложения: вырезает дыры там, где таракан что-то съел. Дыры - в форме печенек MD3,
 * на их месте виден фон окна, вокруг - тёмный рваный край. Слой пишется отдельно, иначе Clear вырезал бы заодно и окно приложения.
 */
internal fun bugBites(): Modifier = Modifier
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val now = BugBites.now
        val paths = bitePaths
        for (pass in 0..1) for (b in BugBites.list) {
            val age = now - b.born
            if (age < 0 || age > BugBites.LIFE) continue
            val k = when {
                age < 350L -> age / 350f
                age > BugBites.LIFE - 2500L -> (BugBites.LIFE - age) / 2500f
                else -> 1f
            }
            val r = b.r * k
            if (paths.isEmpty()) {
                if (pass == 0) drawCircle(Color(0xFF3B2412).copy(alpha = 0.75f), r * 1.14f, Offset(b.x, b.y))
                else drawCircle(Color.Black, r, Offset(b.x, b.y), blendMode = BlendMode.Clear)
                continue
            }
            val path = paths[(b.born % paths.size).toInt()]
            val d = r * 2.3f * (if (pass == 0) 1.14f else 1f)
            withTransform({
                translate(b.x, b.y)
                rotate((b.born % 360L).toFloat(), Offset.Zero)
                scale(d, d, Offset.Zero)
                translate(-0.5f, -0.5f)
            }) {
                if (pass == 0) drawPath(path, Color(0xFF3B2412).copy(alpha = 0.75f))
                else drawPath(path, Color.Black, blendMode = BlendMode.Clear)
            }
        }
    }

private class Roach {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var rot by mutableFloatStateOf(0f)
    var squash by mutableFloatStateOf(0f)
    var label by mutableStateOf<String?>(null)
    var heading = 0f
    var tx = 0f
    var ty = 0f
    var mode = 0 // 0 - бежит, 1 - ест, 2 - раздавлен
    var timer = 0f
    var speed = 0f
    var phase = 0f
    var bites = 0
}

private fun Roach.pickTarget(w: Float, h: Float, rnd: Random, dp: Float) {
    tx = (0.08f + rnd.nextFloat() * 0.84f) * w
    ty = (0.06f + rnd.nextFloat() * 0.84f) * h
    speed = (150f + rnd.nextFloat() * 130f) * dp
}

/** Таракан выбегает из-за случайного края экрана. */
private fun Roach.spawn(w: Float, h: Float, rnd: Random, dp: Float) {
    val m = 50f * dp
    when (rnd.nextInt(4)) {
        0 -> { x = -m; y = rnd.nextFloat() * h }
        1 -> { x = w + m; y = rnd.nextFloat() * h }
        2 -> { x = rnd.nextFloat() * w; y = -m }
        else -> { x = rnd.nextFloat() * w; y = h + m }
    }
    heading = atan2(h / 2f - y, w / 2f - x)
    mode = 0
    squash = 0f
    label = null
    pickTarget(w, h, rnd, dp)
}

private fun bite(r: Roach, nowMs: Long, sizePx: Float, dp: Float, rnd: Random) {
    BugBites.add(
        r.x + cos(r.heading) * sizePx * 0.3f, r.y + sin(r.heading) * sizePx * 0.3f,
        (22f + rnd.nextFloat() * 26f) * dp, nowMs,
    )
}

private fun stepRoach(r: Roach, w: Float, h: Float, dp: Float, dt: Float, rnd: Random, nowMs: Long, sizePx: Float) {
    when (r.mode) {
        2 -> {
            r.timer -= dt
            if (r.timer <= 0f) r.spawn(w, h, rnd, dp)
        }
        1 -> {
            r.timer -= dt
            r.phase += dt * 40f
            r.rot = r.heading * 180f / PI.toFloat() + 90f + 4f * sin(r.phase)
            if (r.timer <= 0f) {
                r.bites--
                if (r.bites > 0) { r.timer = 1.1f; bite(r, nowMs, sizePx, dp, rnd) }
                else { r.mode = 0; r.pickTarget(w, h, rnd, dp) }
            }
        }
        else -> {
            val dx = r.tx - r.x
            val dy = r.ty - r.y
            if (hypot(dx, dy) < 24f * dp) {
                r.mode = 1
                r.bites = 1 + rnd.nextInt(3)
                r.timer = 1.1f
                bite(r, nowMs, sizePx, dp, rnd)
                return
            }
            val pi = PI.toFloat()
            var diff = atan2(dy, dx) - r.heading
            while (diff > pi) diff -= 2f * pi
            while (diff < -pi) diff += 2f * pi
            r.heading += diff.coerceIn(-7f * dt, 7f * dt)
            r.phase += dt * 28f
            r.x += cos(r.heading) * r.speed * dt
            r.y += sin(r.heading) * r.speed * dt
            r.rot = r.heading * 180f / pi + 90f + 6f * sin(r.phase)
        }
    }
}

/**
 * Тараканы бегают по всему экрану и съедают куски интерфейса в форме печенек (дыры рисует [bugBites], дыры потом зарастают).
 * Картинка берётся как есть, с белым фоном, без вырезания - так смешнее. Тап по таракану его давит, через пару секунд выбегает новый.
 */
@Composable
internal fun Cockroaches(count: Int = 6) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            listOf("cockroach.jpg", "cockroach.png", "cockroach.webp", "cockroach.jpeg").firstNotNullOfOrNull { FunAssets.bitmap(ctx, it, 256) }
        }
    }
    DisposableEffect(Unit) { onDispose { BugBites.list.clear() } }
    val img = bmp ?: return
    val density = LocalDensity.current
    val sizeDp = 76.dp
    val sizePx = with(density) { sizeDp.toPx() }
    val crunch = trOr("bug_crunch", "хрусь")
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val dp = density.density
        val roaches = remember(count) { List(count) { Roach() } }
        LaunchedEffect(roaches, w, h) {
            val rnd = Random(System.nanoTime())
            for (r in roaches) {
                r.spawn(w, h, rnd, dp)
                // стартуют не все сразу
                r.x = rnd.nextFloat() * w
                r.y = rnd.nextFloat() * h
            }
            var last = 0L
            while (true) withFrameNanos { t ->
                val nowMs = t / 1_000_000L
                BugBites.now = nowMs
                if (last != 0L) {
                    val dt = ((t - last) / 1e9f).coerceIn(0.001f, 0.05f)
                    for (r in roaches) stepRoach(r, w, h, dp, dt, rnd, nowMs, sizePx)
                    while (BugBites.list.isNotEmpty() && nowMs - BugBites.list[0].born > BugBites.LIFE) BugBites.list.removeAt(0)
                }
                last = t
            }
        }
        for (r in roaches) {
            Box(
                Modifier.offset { IntOffset((r.x - sizePx / 2f).roundToInt(), (r.y - sizePx / 2f).roundToInt()) }.size(sizeDp),
            ) {
                Image(
                    img, null,
                    Modifier.fillMaxSize()
                        .graphicsLayer { rotationZ = r.rot; scaleY = 1f - 0.75f * r.squash; scaleX = 1f + 0.3f * r.squash }
                        .pointerInput(r) {
                            detectTapGestures {
                                if (r.mode != 2) { r.mode = 2; r.timer = 2.2f; r.squash = 1f; r.label = crunch }
                            }
                        },
                    contentScale = ContentScale.Fit,
                )
                val label = r.label
                if (label != null && r.mode == 2) Text(
                    label,
                    Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}
