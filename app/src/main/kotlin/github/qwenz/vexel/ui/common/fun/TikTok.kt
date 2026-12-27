package github.qwenz.vexel.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as M3Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import github.qwenz.vexel.render.CubicsShape
import github.qwenz.vexel.render.appendTo
import github.qwenz.vexel.shapes.ShapeLibrary
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Смешной режим 'тикток MD3': формы Material 3 Expressive везде - на фоне, вместо углов карточек и вместо некоторых букв.
 * Включается в настройках (Смешнявки) или плиткой на главной. Это шутка над проектами, где форм слишком много.
 */
object TikTok {
    var on by mutableStateOf(false)

    /** 'Холодный режим' - мем: к подписям добавляется 🥶, на фоне идёт снег. */
    var cold by mutableStateOf(false)

    /** Общий угол (градусы) для крутящихся букв-форм: один таймер на всё приложение, см. [TikTokTicker]. */
    var spin by mutableFloatStateOf(0f)

    private val ids = listOf(
        "cookie-9", "soft-burst", "flower", "clover-4", "cookie-7", "sunny", "puffy", "pill", "cookie-12", "ghostish",
        "burst", "heart", "clover-8", "oval", "gem", "boom", "cookie-4", "pentagon", "very-sunny", "bun",
    )
    private val shapes: List<Shape> by lazy { ids.mapNotNull { ShapeLibrary.get(it) }.map { CubicsShape(it.cubics) } }

    /** Форма для элемента: при выключенном режиме - обычная [normal], при включённом - своя форма MD3 по ключу [key]. */
    fun shape(key: Any, normal: Shape): Shape {
        if (!on || shapes.isEmpty()) return normal
        return shapes[key.hashCode().absoluteValue % shapes.size]
    }
}

/** Фон из плавающих и медленно вращающихся форм MD3 разных цветов. Рисуется под содержимым. */
@Composable
fun TikTokBackground(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val palette = listOf(
        scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.primary, scheme.tertiary, scheme.secondary,
    )
    val unit = remember {
        listOf("cookie-9", "soft-burst", "flower", "clover-4", "cookie-7", "sunny", "puffy", "cookie-12", "ghostish", "burst", "heart", "clover-8", "gem", "pentagon", "cookie-4", "pill")
            .mapNotNull { ShapeLibrary.get(it) }.map { CubicsShape(it.cubics) to it.cubics.appendTo(Path(), 0f, 0f, 1f, 1f) }
    }
    class Blob(val x: Float, val y: Float, val size: Float, val spin: Float, val phase: Float, val color: Int, val shape: Int, val alpha: Float)
    val blobs = remember(unit.size) {
        val r = Random(98)
        List(18) {
            Blob(
                r.nextFloat(), r.nextFloat(), 0.16f + r.nextFloat() * 0.34f, (if (r.nextBoolean()) 1f else -1f) * (0.5f + r.nextFloat()),
                r.nextFloat() * 6.28f, r.nextInt(palette.size), r.nextInt(unit.size.coerceAtLeast(1)), 0.16f + r.nextFloat() * 0.22f,
            )
        }
    }
    val t by rememberInfiniteTransition(label = "tiktok").animateFloat(
        0f, 1f, infiniteRepeatable(tween(60000, easing = LinearEasing), RepeatMode.Restart), label = "tiktokT",
    )
    if (unit.isEmpty()) return
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val base = size.minDimension
        for (b in blobs) {
            val s = base * b.size
            val cx = w * b.x + sin(b.phase + t * 2f * PI.toFloat()) * base * 0.05f
            val cy = h * b.y + cos(b.phase + t * 2f * PI.toFloat()) * base * 0.05f
            val (_, path) = unit[b.shape]
            withTransform({
                translate(cx, cy)
                rotate(t * 360f * b.spin, Offset.Zero)
                scale(s, s, Offset.Zero)
                translate(-0.5f, -0.5f)
            }) { drawPath(path, palette[b.color].copy(alpha = b.alpha)) }
        }
    }
}

/** Фигуры вместо букв: любая буква (и русская, и латинская) превращается в одну из них. */
private val letterShapes = listOf(
    "cookie-9", "soft-burst", "flower", "clover-4", "cookie-7", "sunny", "puffy", "pill", "cookie-12", "ghostish",
    "burst", "heart", "clover-8", "oval", "gem", "boom", "cookie-4", "pentagon", "very-sunny", "bun",
)

/** Один таймер на всё приложение: крутит буквы-формы, один оборот в секунду. Кладётся в корень, работает только при включённом режиме. */
@Composable
fun TikTokTicker() {
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { TikTok.spin = (((it - start) / 1_000_000L) % 1000L) / 1000f * 360f }
    }
}

private val coldSuffix = listOf(
    " \uD83E\uDD76", " \u2744\uFE0F", " \uD83E\uDDCA",
    " \u042d\u0422\u041e \u041e\u0427\u0415\u041d\u042c \u0425\u041e\u041b\u041e\u0414\u041d\u041e\uD83E\uDD76\uD83E\uDD76",
    " \u042d\u0422\u041e VERY QCOLD", " QCOLD", " \u0425\u041e\u041b\u041e\u0414\u041d\u041e",
    " \u042d\u0422\u041e\u0422 \u041f\u0410\u0420\u0415\u041d\u042c - \u041a\u041e\u0417\u0415\u041b",
)

/** В холодном режиме дописывает к короткой подписи холодный смайлик (или слово 'холодно'); числа и длинные тексты не трогает. */
private val archSuffix = listOf(" (i use arch btw)", " btw", " :: arch btw", " # i use arch btw", " [btw]", " - pacman -Syu", " (btw i use arch)")

private fun coldify(text: String): String {
    if (Seasons.linux && !Seasons.terminal) {
        if (text.length < 3 || text.length > 40 || text.any { it.isDigit() || it == '\n' } || text.none { it.isLetter() }) return text
        return text + archSuffix[text.hashCode().let { if (it < 0) -it else it } % archSuffix.size]
    }
    if (!TikTok.cold || text.length < 3 || text.length > 48 || text.any { it.isDigit() || it == '\n' }) return text
    if (text.none { it.isLetter() }) return text
    return text + coldSuffix[text.hashCode().let { if (it < 0) -it else it } % coldSuffix.size]
}

private fun hasFunLetters(text: String): Boolean = text.any { it.isLetter() }

/**
 * Текст, в котором при включённом тикток-режиме КАЖДАЯ буква заменяется крутящейся формой MD3.
 * При выключенном режиме - обычный Text.
 */
@Composable
fun FunText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    if (!TikTok.on || !hasFunLetters(text)) {
        M3Text(text, modifier, color = color, style = style, maxLines = maxLines, textAlign = textAlign, overflow = overflow, softWrap = softWrap, minLines = minLines, onTextLayout = onTextLayout)
        return
    }
    val fill = if (color != Color.Unspecified) color else if (style.color != Color.Unspecified) style.color else LocalContentColor.current
    val size: TextUnit = if (style.fontSize != TextUnit.Unspecified) style.fontSize else 16.sp
    val built = remember(text, size, fill) {
        var n = 0
        val inline = HashMap<String, InlineTextContent>()
        val str: AnnotatedString = buildAnnotatedString {
            for (ch in text) {
                if (!ch.isLetter()) { append(ch); continue }
                val id = "s$n"
                val sh = ShapeLibrary.get(letterShapes[(n + ch.lowercaseChar().code) % letterShapes.size])
                n++
                if (sh == null) { append(ch); continue }
                val shape = CubicsShape(sh.cubics)
                val k = n
                inline[id] = InlineTextContent(Placeholder(size * 0.85f, size * 0.85f, PlaceholderVerticalAlign.TextCenter)) {
                    Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = if (k % 2 == 0) TikTok.spin else -TikTok.spin }.background(fill, shape))
                }
                appendInlineContent(id, ch.toString())
            }
        }
        str to inline
    }
    M3Text(
        built.first, modifier, color = color, style = style, maxLines = maxLines, textAlign = textAlign, overflow = overflow,
        softWrap = softWrap, minLines = minLines, inlineContent = built.second, onTextLayout = onTextLayout ?: {},
    )
}

/**
 * Замена material3 Text для всего приложения: те же параметры, но при тикток-режиме буквы превращаются в формы.
 * Подключается заменой импорта androidx.compose.material3.Text на github.qwenz.vexel.ui.common.Text.
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val shown = coldify(text)
    if (!TikTok.on || !hasFunLetters(shown)) {
        M3Text(
            text = shown, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight,
            fontFamily = fontFamily, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign,
            lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
            onTextLayout = onTextLayout, style = style,
        )
        return
    }
    val merged = style.merge(
        TextStyle(
            fontSize = fontSize, fontWeight = fontWeight, fontStyle = fontStyle, fontFamily = fontFamily,
            letterSpacing = letterSpacing, textDecoration = textDecoration, lineHeight = lineHeight,
        ),
    )
    FunText(shown, modifier, merged, color, maxLines, textAlign, overflow, softWrap, minLines, onTextLayout)
}

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    M3Text(
        text = text, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight,
        fontFamily = fontFamily, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign,
        lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        inlineContent = inlineContent, onTextLayout = onTextLayout ?: {}, style = style,
    )
}

/** Фон 'холодного режима': падающий снег и лёгкая ледяная дымка. */
@Composable
fun ColdBackground(modifier: Modifier = Modifier) {
    class Flake(val x: Float, val y: Float, val r: Float, val speed: Float, val sway: Float, val phase: Float)
    val flakes = remember {
        val r = Random(7)
        List(60) { Flake(r.nextFloat(), r.nextFloat(), 1.5f + r.nextFloat() * 4.5f, 0.4f + r.nextFloat(), r.nextFloat() * 0.03f, r.nextFloat() * 6.28f) }
    }
    val t by rememberInfiniteTransition(label = "cold").animateFloat(
        0f, 1f, infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart), label = "coldT",
    )
    Canvas(modifier) {
        drawRect(Color(0xFF7FD3FF).copy(alpha = 0.10f))
        val d = density
        for (f in flakes) {
            val yy = ((f.y + t * f.speed * 2f) % 1f) * size.height
            val xx = (f.x + sin(f.phase + t * 2f * PI.toFloat() * 3f) * f.sway) * size.width
            drawCircle(Color.White.copy(alpha = 0.55f), f.r * d, Offset(xx, yy))
        }
        // льдины по углам
        val big = size.minDimension * 0.55f
        iceCorner(0f, 0f, 1f, 1f, big)
        iceCorner(size.width, 0f, -1f, 1f, big)
        iceCorner(0f, size.height, 1f, -1f, big)
        iceCorner(size.width, size.height, -1f, -1f, big)
    }
}

private val iceShards = listOf(
    listOf(0f to 0f, 1.0f to 0f, 0.82f to 0.18f, 0.9f to 0.34f, 0.62f to 0.3f, 0.5f to 0.55f, 0.36f to 0.3f, 0.2f to 0.42f, 0f to 0.8f),
    listOf(0f to 0f, 0.6f to 0f, 0.45f to 0.12f, 0.5f to 0.22f, 0.3f to 0.2f, 0.2f to 0.35f, 0.1f to 0.22f, 0f to 0.45f),
)

/** Льдина в углу: два слоя зубчатых осколков. [sx], [sy] - направление от угла (1 или -1). */
private fun DrawScope.iceCorner(cx: Float, cy: Float, sx: Float, sy: Float, s: Float) {
    for ((i, pts) in iceShards.withIndex()) {
        val p = Path()
        pts.forEachIndexed { k, pt ->
            val px = cx + sx * pt.first * s
            val py = cy + sy * pt.second * s
            if (k == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        drawPath(p, if (i == 0) Color(0xFFBDEBFF).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.75f))
        drawPath(p, Color(0xFF3AA9E0).copy(alpha = 0.5f), style = Stroke(2f * density))
    }
}

/** Сосульки по верхнему краю элемента в холодном режиме (на кнопках и пунктах дока). */
fun Modifier.iceCaps(): Modifier = drawWithContent {
    drawContent()
    if (TikTok.cold) {
        val w = size.width
        val h = size.height
        for (i in 0 until 3) {
            val x0 = w * (0.1f + i * 0.3f)
            val bw = w * 0.22f
            val len = h * (0.28f + 0.12f * ((i * 7) % 3))
            val p = Path().apply { moveTo(x0, 0f); lineTo(x0 + bw, 0f); lineTo(x0 + bw * 0.5f, len); close() }
            drawPath(p, Color(0xFFD9F3FF).copy(alpha = 0.95f))
            drawPath(p, Color(0xFF3AA9E0).copy(alpha = 0.6f), style = Stroke(1.2f * density))
        }
    }
}

/** Все фоны смешных режимов сразу: тикток-формы и холодный снег. */
@Composable
fun FunBackdrop(modifier: Modifier = Modifier) {
    if (TikTok.on) TikTokBackground(modifier)
    if (TikTok.cold) ColdBackground(modifier)
}
