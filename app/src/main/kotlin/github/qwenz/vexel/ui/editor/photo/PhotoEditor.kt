package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.common.adaptiveShape
import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.render.Assets
import github.qwenz.vexel.render.ImageAdjust
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.Text
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import android.graphics.Canvas as ACanvas
import android.graphics.ColorMatrix as AColorMatrix

/**
 * Отдельный экран правки фото: обрезка по рамке с пропорциями, цвет (яркость, контраст, насыщенность, тепло, оттенок, выцветание, фильтры),
 * рисование и текст поверх. По 'Готово' всё запекается в новую картинку, слой подменяется.
 */
private enum class PTab { CROP, ADJUST, DRAW, TEXT }

private enum class PH { NONE, TL, TR, BL, BR, L, R, T, B, MOVE }

private class PStroke(val pts: List<Offset>, val color: Int, val width: Float)

private class PText(val text: String, val color: Int, val pos: Offset, val size: Float)

private class PFit(val s: Float, val ox: Float, val oy: Float)

private fun fitOf(aw: Float, ah: Float, w: Int, h: Int): PFit {
    val pad = 8f
    val s = max(0.01f, min((aw - 2 * pad) / w, (ah - 2 * pad) / h))
    return PFit(s, (aw - w * s) / 2f, (ah - h * s) / 2f)
}

private class PBake(val name: String, val nw: Float, val nh: Float, val ncx: Float, val ncy: Float)

/** Уменьшенная копия для предпросмотра: перерисовка кадра с цветовой матрицей на огромном фото была главной причиной рывков. */
private fun previewOf(b: Bitmap): Bitmap {
    val m = max(b.width, b.height)
    if (m <= 1600) return b
    val k = 1600f / m
    return Bitmap.createScaledBitmap(b, max(1, (b.width * k).roundToInt()), max(1, (b.height * k).roundToInt()), true)
}

/** Сглаженная линия через середины отрезков: штрих без изломов. */
private fun smoothCompose(pts: List<Offset>, sx: (Float) -> Float, sy: (Float) -> Float): Path = Path().apply {
    moveTo(sx(pts[0].x), sy(pts[0].y))
    if (pts.size == 2) lineTo(sx(pts[1].x), sy(pts[1].y))
    for (i in 1 until pts.size - 1) {
        val mx = (pts[i].x + pts[i + 1].x) / 2f; val my = (pts[i].y + pts[i + 1].y) / 2f
        quadraticBezierTo(sx(pts[i].x), sy(pts[i].y), sx(mx), sy(my))
    }
    if (pts.size > 2) lineTo(sx(pts.last().x), sy(pts.last().y))
}

private fun smoothAndroid(pts: List<Offset>): android.graphics.Path = android.graphics.Path().apply {
    moveTo(pts[0].x, pts[0].y)
    if (pts.size == 2) lineTo(pts[1].x, pts[1].y)
    for (i in 1 until pts.size - 1) {
        val mx = (pts[i].x + pts[i + 1].x) / 2f; val my = (pts[i].y + pts[i + 1].y) / 2f
        quadTo(pts[i].x, pts[i].y, mx, my)
    }
    if (pts.size > 2) lineTo(pts.last().x, pts.last().y)
}

private val PBG = Color(0xFF000000)
private val PPANEL = Color(0xFF1C1C1E)
private val PCHIP = Color(0xFF2C2C2E)
private val PGRAY = Color(0xFF8E8E93)

@Composable
private fun PChip(selected: Boolean, onClick: () -> Unit, text: String, enabled: Boolean = true) {
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
        io.github.neoruaa.glasmio.ui.GlasmioButton(
            onClick = onClick, enabled = enabled, size = io.github.neoruaa.glasmio.ui.GlasmioButtonSize.Medium,
            emphasis = if (selected) io.github.neoruaa.glasmio.glass.GlassEmphasis.Prominent else io.github.neoruaa.glasmio.glass.GlassEmphasis.Regular,
        ) { Text(text, color = if (enabled) Color.White else PGRAY, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
        return
    }
    val bg by animateColorAsState(if (selected) Color.White else PCHIP, tween(160), label = "pchipBg")
    val fg by animateColorAsState(if (selected) Color.Black else if (enabled) Color.White else PGRAY, tween(160), label = "pchipFg")
    Box(
        Modifier.height(36.dp).clip(if (github.qwenz.vexel.ui.common.UiStyle.modern) github.qwenz.vexel.ui.theme.DsShape.chip else adaptiveShape(18.dp)).background(bg).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fg, style = MaterialTheme.typography.labelLarge) }
}

/** Ползунок в стиле iOS: тонкая дорожка, заливка от нуля или от начала, ручка ловит палец сразу, у середины прилипает. */
@Composable
private fun PSlider(value: Float, range: ClosedFloatingPointRange<Float>, center: Float?, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val cb by rememberUpdatedState(onChange)
    val accent = MaterialTheme.colorScheme.primary
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
        github.qwenz.vexel.ui.common.Slider(
            value = value,
            onValueChange = { v ->
                val near = center != null && abs(v - center) < (range.endInclusive - range.start) * 0.02f
                cb(if (near) center!! else v)
            },
            modifier = modifier, valueRange = range,
        )
        return
    }
    Canvas(
        modifier.height(40.dp).pointerInput(range) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pad = 14.dp.toPx()
                fun at(x: Float) {
                    val f = ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)
                    var v = range.start + (range.endInclusive - range.start) * f
                    if (center != null && abs(v - center) < (range.endInclusive - range.start) * 0.02f) v = center
                    cb(v)
                }
                at(down.position.x); down.consume()
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    at(ch.position.x); ch.consume()
                }
            }
        },
    ) {
        val pad = 14.dp.toPx()
        val w = size.width - 2 * pad
        val cy = size.height / 2f
        val f = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        val x = pad + w * f
        val x0 = pad + w * (if (center != null) ((center - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f) else 0f)
        val th = 4.dp.toPx()
        drawRoundRect(Color(0xFF3A3A3C), Offset(pad, cy - th / 2f), Size(w, th), androidx.compose.ui.geometry.CornerRadius(th / 2f))
        drawRoundRect(accent, Offset(min(x, x0), cy - th / 2f), Size(abs(x - x0), th), androidx.compose.ui.geometry.CornerRadius(th / 2f))
        if (center != null) drawCircle(Color(0xFF8E8E93), 2.dp.toPx(), Offset(x0, cy - 9.dp.toPx()))
        drawCircle(Color(0x40000000), 13.dp.toPx(), Offset(x, cy + 1.5.dp.toPx()))
        drawCircle(Color.White, 12.dp.toPx(), Offset(x, cy))
    }
}

// ------------------------------------------------------------------ цвет

private fun satM(v: Float) = AColorMatrix().apply { setSaturation(v) }

private fun contrastM(k: Float): AColorMatrix {
    val t = (1f - k) * 127.5f
    return AColorMatrix(floatArrayOf(k, 0f, 0f, 0f, t, 0f, k, 0f, 0f, t, 0f, 0f, k, 0f, t, 0f, 0f, 0f, 1f, 0f))
}

private fun shiftM(r: Float, g: Float, b: Float) =
    AColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, r, 0f, 1f, 0f, 0f, g, 0f, 0f, 1f, 0f, b, 0f, 0f, 0f, 1f, 0f))

private fun scaleM(r: Float, g: Float, b: Float) =
    AColorMatrix(floatArrayOf(r, 0f, 0f, 0f, 0f, 0f, g, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f))

private fun hueM(deg: Float): AColorMatrix {
    val r = deg * PI.toFloat() / 180f
    val c = cos(r); val s = sin(r)
    val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
    return AColorMatrix(floatArrayOf(
        lr + c * (1 - lr) + s * -lr, lg + c * -lg + s * -lg, lb + c * -lb + s * (1 - lb), 0f, 0f,
        lr + c * -lr + s * 0.143f, lg + c * (1 - lg) + s * 0.140f, lb + c * -lb + s * -0.283f, 0f, 0f,
        lr + c * -lr + s * -(1 - lr), lg + c * -lg + s * lg, lb + c * (1 - lb) + s * lb, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ))
}

private class Fx(val filter: Int, val bright: Float, val contrast: Float, val sat: Float, val hue: Float, val warm: Float, val fade: Float)

private fun fxMatrix(p: Fx): AColorMatrix {
    val m = AColorMatrix()
    when (p.filter) {
        1 -> m.postConcat(satM(0f))
        2 -> m.postConcat(AColorMatrix(floatArrayOf(0.393f, 0.769f, 0.189f, 0f, 0f, 0.349f, 0.686f, 0.168f, 0f, 0f, 0.272f, 0.534f, 0.131f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
        3 -> m.postConcat(AColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)))
        4 -> m.postConcat(scaleM(1.12f, 1.0f, 0.86f))
        5 -> m.postConcat(scaleM(0.88f, 1.0f, 1.14f))
        6 -> { m.postConcat(contrastM(0.78f)); m.postConcat(shiftM(18f, 18f, 18f)) }
        7 -> { m.postConcat(satM(1.5f)); m.postConcat(contrastM(1.12f)) }
    }
    if (p.sat != 1f) m.postConcat(satM(p.sat.coerceIn(0f, 3f)))
    if (p.hue != 0f) m.postConcat(hueM(p.hue))
    if (p.warm != 0f) { val w = p.warm.coerceIn(-1f, 1f); m.postConcat(scaleM(1f + 0.22f * w, 1f + 0.02f * w, 1f - 0.28f * w)) }
    if (p.fade > 0f) { m.postConcat(contrastM(1f - 0.3f * p.fade)); val s = 24f * p.fade; m.postConcat(shiftM(s, s, s)) }
    if (p.contrast != 1f) m.postConcat(contrastM(p.contrast.coerceIn(0f, 3f)))
    if (p.bright != 0f) { val d = p.bright.coerceIn(-1f, 1f) * 255f; m.postConcat(shiftM(d, d, d)) }
    return m
}

// ------------------------------------------------------------------ загрузка

/** Картинка слоя такой, какой она видна: с обрезкой слоя и отражениями. */
private fun loadPhoto(n: Node): Bitmap? {
    val full = Assets.bitmap(n.asset) ?: return null
    val img = if (n.hasCrop) ImageAdjust.cropped(full, n.asset, n.cropL, n.cropT, n.cropR, n.cropB) else full
    var b = img.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false) ?: return null
    if (n.flipX || n.flipY) {
        val m = Matrix(); m.postScale(if (n.flipX) -1f else 1f, if (n.flipY) -1f else 1f)
        b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }
    return b
}

// ------------------------------------------------------------------ рамка обрезки

private fun hitCrop(r: Rect, p: Offset, th: Float): PH {
    val nl = abs(p.x - r.left) < th; val nr = abs(p.x - r.right) < th
    val nt = abs(p.y - r.top) < th; val nb = abs(p.y - r.bottom) < th
    val inX = p.x in (r.left - th)..(r.right + th); val inY = p.y in (r.top - th)..(r.bottom + th)
    return when {
        nl && nt -> PH.TL; nr && nt -> PH.TR; nl && nb -> PH.BL; nr && nb -> PH.BR
        nl && inY -> PH.L; nr && inY -> PH.R; nt && inX -> PH.T; nb && inX -> PH.B
        r.contains(p) -> PH.MOVE
        else -> PH.NONE
    }
}

private fun dragCrop(r: Rect, h: PH, d: Offset, bw: Float, bh: Float, ratio: Float): Rect {
    if (h == PH.NONE) return r
    val minS = min(24f, min(bw, bh) / 2f)
    var l = r.left; var t = r.top; var rt = r.right; var b = r.bottom
    if (h == PH.MOVE) {
        val dx = d.x.coerceIn(-l, bw - rt); val dy = d.y.coerceIn(-t, bh - b)
        return Rect(l + dx, t + dy, rt + dx, b + dy)
    }
    if (h == PH.TL || h == PH.L || h == PH.BL) l = (l + d.x).coerceIn(0f, rt - minS)
    if (h == PH.TR || h == PH.R || h == PH.BR) rt = (rt + d.x).coerceIn(l + minS, bw)
    if (h == PH.TL || h == PH.T || h == PH.TR) t = (t + d.y).coerceIn(0f, b - minS)
    if (h == PH.BL || h == PH.B || h == PH.BR) b = (b + d.y).coerceIn(t + minS, bh)
    if (ratio <= 0f) return Rect(l, t, rt, b)
    // с фиксированными пропорциями противоположный угол (край) стоит на месте
    val cx0 = (r.left + r.right) / 2f; val cy0 = (r.top + r.bottom) / 2f
    val ax: Float; val ay: Float; val sx: Int; val sy: Int
    when (h) {
        PH.TL -> { ax = r.right; ay = r.bottom; sx = -1; sy = -1 }
        PH.TR -> { ax = r.left; ay = r.bottom; sx = 1; sy = -1 }
        PH.BL -> { ax = r.right; ay = r.top; sx = -1; sy = 1 }
        PH.BR -> { ax = r.left; ay = r.top; sx = 1; sy = 1 }
        PH.L -> { ax = r.right; ay = cy0; sx = -1; sy = 0 }
        PH.R -> { ax = r.left; ay = cy0; sx = 1; sy = 0 }
        PH.T -> { ax = cx0; ay = r.bottom; sx = 0; sy = -1 }
        else -> { ax = cx0; ay = r.top; sx = 0; sy = 1 }
    }
    var w = rt - l; var hh = b - t
    if (h == PH.T || h == PH.B) w = hh * ratio else hh = w / ratio
    val maxW = when (sx) { 1 -> bw - ax; -1 -> ax; else -> 2f * min(ax, bw - ax) }
    val maxH = when (sy) { 1 -> bh - ay; -1 -> ay; else -> 2f * min(ay, bh - ay) }
    val k = min(1f, min(maxW / w, maxH / hh))
    w *= k; hh *= k
    val x0 = when (sx) { 1 -> ax; -1 -> ax - w; else -> ax - w / 2f }
    val y0 = when (sy) { 1 -> ay; -1 -> ay - hh; else -> ay - hh / 2f }
    return Rect(x0, y0, x0 + w, y0 + hh)
}

private fun nearestText(texts: List<PText>, p: Offset, th: Float): Int {
    var best = -1; var bd = th
    for ((i, t) in texts.withIndex()) {
        val d = (t.pos - p).getDistance()
        if (d < bd) { bd = d; best = i }
    }
    return best
}

private val PHOTO_COLORS = listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFF4D4D.toInt(), 0xFFFF9F1C.toInt(), 0xFFFFDD44.toInt(), 0xFF4CD964.toInt(), 0xFF30A9DE.toInt(), 0xFF5856D6.toInt(), 0xFFFF2D92.toInt())

@Composable
fun PhotoEditorDialog(state: EditorState, node: Node, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val d = LocalDensity.current.density
    val src = remember(node.id) { loadPhoto(node) }
    if (src == null) { LaunchedEffect(Unit) { onDismiss() }; return }

    var work by remember { mutableStateOf(src) }
    var crop by remember { mutableStateOf(Rect(0f, 0f, src.width.toFloat(), src.height.toFloat())) }
    var ratio by remember { mutableFloatStateOf(0f) }
    var tab by remember { mutableStateOf(PTab.CROP) }
    var filter by remember { mutableIntStateOf(node.imgFilter) }
    var bright by remember { mutableFloatStateOf(node.imgBright) }
    var contrast by remember { mutableFloatStateOf(node.imgContrast) }
    var sat by remember { mutableFloatStateOf(node.imgSat) }
    var hue by remember { mutableFloatStateOf(node.imgHue) }
    var warm by remember { mutableFloatStateOf(0f) }
    var fade by remember { mutableFloatStateOf(0f) }
    var param by remember { mutableIntStateOf(3) }
    val strokes = remember { mutableStateListOf<PStroke>() }
    val live = remember { mutableStateListOf<Offset>() }
    val texts = remember { mutableStateListOf<PText>() }
    var sel by remember { mutableIntStateOf(-1) }
    var penColor by remember { mutableIntStateOf(0xFFFF4D4D.toInt()) }
    var penWidth by remember { mutableFloatStateOf(8f) }
    var textColor by remember { mutableIntStateOf(0xFFFFFFFF.toInt()) }
    var textInput by remember { mutableStateOf("") }
    var area by remember { mutableStateOf(IntSize.Zero) }
    var cropDrag by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var cropJob by remember { mutableStateOf<Job?>(null) }

    val fx = Fx(filter, bright, contrast, sat, hue, warm, fade)
    val cf = remember(filter, bright, contrast, sat, hue, warm, fade) { ColorFilter.colorMatrix(ColorMatrix(fxMatrix(fx).array)) }
    val img = remember(work) { previewOf(work).asImageBitmap() }
    val unit = max(work.width, work.height) / 1000f   // единица кисти и текста в пикселях картинки

    fun fullCrop() { crop = Rect(0f, 0f, work.width.toFloat(), work.height.toFloat()); ratio = 0f }

    fun animateCrop(target: Rect) {
        val from = crop
        cropJob?.cancel()
        cropJob = scope.launch {
            val a = Animatable(0f)
            a.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) {
                val k = value
                crop = Rect(from.left + (target.left - from.left) * k, from.top + (target.top - from.top) * k,
                    from.right + (target.right - from.right) * k, from.bottom + (target.bottom - from.bottom) * k)
            }
        }
    }

    fun setRatio(r: Float) {
        ratio = r
        if (r > 0f) {
            val bw = work.width.toFloat(); val bh = work.height.toFloat()
            // самый большой прямоугольник нужных пропорций с центром в центре текущей рамки
            var w = bw; var h = w / r
            if (h > bh) { h = bh; w = h * r }
            val cx = ((crop.left + crop.right) / 2f).coerceIn(w / 2f, bw - w / 2f)
            val cy = ((crop.top + crop.bottom) / 2f).coerceIn(h / 2f, bh - h / 2f)
            animateCrop(Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f))
        }
    }

    fun resetFx() { filter = 0; bright = 0f; contrast = 1f; sat = 1f; hue = 0f; warm = 0f; fade = 0f }

    fun rotate() {
        val w0 = work.width; val h0 = work.height
        val m = Matrix(); m.postRotate(90f)
        work = Bitmap.createBitmap(work, 0, 0, w0, h0, m, true)
        val ns = strokes.map { s -> PStroke(s.pts.map { Offset(h0 - it.y, it.x) }, s.color, s.width) }
        strokes.clear(); strokes.addAll(ns)
        val nt = texts.map { t -> PText(t.text, t.color, Offset(h0 - t.pos.y, t.pos.x), t.size) }
        texts.clear(); texts.addAll(nt)
        fullCrop()
    }

    fun flip() {
        val w0 = work.width
        val m = Matrix(); m.postScale(-1f, 1f)
        work = Bitmap.createBitmap(work, 0, 0, w0, work.height, m, true)
        val ns = strokes.map { s -> PStroke(s.pts.map { Offset(w0 - it.x, it.y) }, s.color, s.width) }
        strokes.clear(); strokes.addAll(ns)
        val nt = texts.map { t -> PText(t.text, t.color, Offset(w0 - t.pos.x, t.pos.y), t.size) }
        texts.clear(); texts.addAll(nt)
        fullCrop()
    }

    fun done() {
        if (saving) return
        val full = crop.left <= 0.5f && crop.top <= 0.5f && crop.right >= work.width - 0.5f && crop.bottom >= work.height - 0.5f
        val untouched = work === src && full && strokes.isEmpty() && texts.isEmpty() &&
            warm == 0f && fade == 0f && filter == node.imgFilter && bright == node.imgBright && contrast == node.imgContrast &&
            sat == node.imgSat && hue == node.imgHue
        if (untouched) { onDismiss(); return }
        val cr = crop; val wk = work; val ss = strokes.toList(); val tt = texts.toList(); val fm0 = fxMatrix(fx)
        saving = true
        scope.launch {
            val res: PBake? = withContext(Dispatchers.Default) {
                runCatching {
                    val cw = cr.width.roundToInt().coerceAtLeast(1); val ch = cr.height.roundToInt().coerceAtLeast(1)
                    val out = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
                    val c = ACanvas(out)
                    val pt = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                    pt.colorFilter = ColorMatrixColorFilter(fm0)
                    c.drawBitmap(wk, -cr.left, -cr.top, pt)
                    c.translate(-cr.left, -cr.top)
                    val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                    for (s in ss) {
                        sp.color = s.color; sp.strokeWidth = s.width
                        if (s.pts.size == 1) { sp.style = Paint.Style.FILL; c.drawCircle(s.pts[0].x, s.pts[0].y, s.width / 2f, sp); sp.style = Paint.Style.STROKE }
                        else c.drawPath(smoothAndroid(s.pts), sp)
                    }
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = android.graphics.Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
                    for (t in tt) {
                        tp.color = t.color; tp.textSize = t.size
                        tp.setShadowLayer(t.size * 0.08f, 0f, t.size * 0.03f, 0x66000000)
                        val fm = tp.fontMetrics
                        c.drawText(t.text, t.pos.x, t.pos.y - (fm.ascent + fm.descent) / 2f, tp)
                    }
                    val name = Assets.saveBitmap(out) ?: error("save")
                    val sc = node.w / src.width.toFloat()
                    val dx = (cr.left + cr.width / 2f - wk.width / 2f) * sc
                    val dy = (cr.top + cr.height / 2f - wk.height / 2f) * sc
                    val a = node.rotation * PI.toFloat() / 180f
                    PBake(name, cw * sc, ch * sc, node.cx + dx * cos(a) - dy * sin(a), node.cy + dx * sin(a) + dy * cos(a))
                }.getOrNull()
            }
            saving = false
            if (res != null) {
                state.updateNode(node.id) {
                    it.copy(
                        asset = res.name, cropL = 0f, cropT = 0f, cropR = 0f, cropB = 0f,
                        imgBright = 0f, imgContrast = 1f, imgSat = 1f, imgHue = 0f, imgFilter = 0, flipX = false, flipY = false,
                        w = res.nw, h = res.nh, x = res.ncx - res.nw / 2f, y = res.ncy - res.nh / 2f,
                    )
                }
                onDismiss()
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        PhotoGlass {
        Box(Modifier.fillMaxSize().background(PBG)) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 8.dp, bottom = 6.dp)) {
                // --- верх: закрыть и готово
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) github.qwenz.vexel.ui.common.QIconButton(Ico.Close, onDismiss, label = tr("close"), size = 46.dp)
                    else Box(Modifier.size(46.dp).clip(CircleShape).background(PCHIP).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                        QIcon(Ico.Close, tint = Color.White, size = 24.dp)
                    }
                    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) io.github.neoruaa.glasmio.ui.GlasmioButton(
                        onClick = { done() }, emphasis = io.github.neoruaa.glasmio.glass.GlassEmphasis.Prominent,
                    ) {
                        QIcon(Ico.Check, tint = Color.White, size = 20.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(tr("done"), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    } else Row(
                        Modifier.clip(RoundedCornerShape(50)).background(scheme.primary).clickable { done() }.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QIcon(Ico.Check, tint = scheme.onPrimary, size = 22.dp)
                        Text(tr("done"), color = scheme.onPrimary, style = MaterialTheme.typography.titleMedium)
                    }
                }

                // --- картинка
                Canvas(
                    Modifier.weight(1f).fillMaxWidth().onSizeChanged { area = it }
                        .pointerInput(tab) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                fun toImage(p: Offset): Offset {
                                    val f = fitOf(area.width.toFloat(), area.height.toFloat(), work.width, work.height)
                                    return Offset((p.x - f.ox) / f.s, (p.y - f.oy) / f.s)
                                }
                                val f0 = fitOf(area.width.toFloat(), area.height.toFloat(), work.width, work.height)
                                var handle = PH.NONE
                                var dragSel = -1
                                var moved = false
                                val ip0 = toImage(down.position)
                                when (tab) {
                                    PTab.CROP -> { handle = hitCrop(crop, ip0, 34f * d / f0.s); cropJob?.cancel(); cropDrag = handle != PH.NONE }
                                    PTab.DRAW -> { live.clear(); live.add(ip0) }
                                    PTab.TEXT -> dragSel = nearestText(texts, ip0, 70f * d / f0.s)
                                    else -> {}
                                }
                                if (dragSel >= 0) sel = dragSel
                                if (handle != PH.NONE || tab == PTab.DRAW || dragSel >= 0) down.consume()
                                var last = down.position
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val cnt = ev.changes.count { it.pressed }
                                    if (cnt >= 2) {
                                        // два пальца: масштаб выбранного текста; штрих отменяется
                                        if (tab == PTab.TEXT && sel in texts.indices) {
                                            val z = ev.calculateZoom()
                                            if (z.isFinite() && z > 0f) { val t = texts[sel]; texts[sel] = PText(t.text, t.color, t.pos, (t.size * z).coerceIn(10f * unit, 400f * unit)) }
                                        }
                                        if (tab == PTab.DRAW) live.clear()
                                        ev.changes.forEach { it.consume() }
                                        continue
                                    }
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                    val f = fitOf(area.width.toFloat(), area.height.toFloat(), work.width, work.height)
                                    val drag = ch.position - last
                                    last = ch.position
                                    if (drag == Offset.Zero) continue
                                    moved = true
                                    when (tab) {
                                        PTab.CROP -> if (handle != PH.NONE) { crop = dragCrop(crop, handle, drag / f.s, work.width.toFloat(), work.height.toFloat(), ratio); ch.consume() }
                                        PTab.DRAW -> {
                                            val p = toImage(ch.position)
                                            val lp = live.lastOrNull()
                                            if (lp == null || (p - lp).getDistance() * f.s > 2f * d) live.add(p)
                                            ch.consume()
                                        }
                                        PTab.TEXT -> if (dragSel in texts.indices) {
                                            val t = texts[dragSel]
                                            texts[dragSel] = PText(t.text, t.color, t.pos + drag / f.s, t.size); ch.consume()
                                        }
                                        else -> {}
                                    }
                                }
                                if (tab == PTab.DRAW && live.isNotEmpty()) { strokes.add(PStroke(live.toList(), penColor, penWidth * unit)); live.clear() }
                                if (tab == PTab.TEXT && !moved && dragSel < 0) sel = -1
                                cropDrag = false
                            }
                        },
                ) {
                    val f = fitOf(size.width, size.height, work.width, work.height)
                    val iw = (work.width * f.s).roundToInt(); val ih = (work.height * f.s).roundToInt()
                    drawImage(img, dstOffset = IntOffset(f.ox.roundToInt(), f.oy.roundToInt()), dstSize = IntSize(iw, ih), colorFilter = cf)
                    fun sx(x: Float) = f.ox + x * f.s
                    fun sy(y: Float) = f.oy + y * f.s
                    // рисунок
                    fun strokePath(pts: List<Offset>): Path = smoothCompose(pts, { sx(it) }, { sy(it) })
                    for (s in strokes) {
                        if (s.pts.size == 1) drawCircle(Color(s.color), s.width * f.s / 2f, Offset(sx(s.pts[0].x), sy(s.pts[0].y)))
                        else drawPath(strokePath(s.pts), Color(s.color), style = Stroke(s.width * f.s, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    if (live.size == 1) drawCircle(Color(penColor), penWidth * unit * f.s / 2f, Offset(sx(live[0].x), sy(live[0].y)))
                    else if (live.size > 1) drawPath(strokePath(live.toList()), Color(penColor), style = Stroke(penWidth * unit * f.s, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    // текст
                    drawIntoCanvas { cv ->
                        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = android.graphics.Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
                        for ((i, t) in texts.withIndex()) {
                            tp.color = t.color; tp.textSize = t.size * f.s
                            tp.setShadowLayer(t.size * f.s * 0.08f, 0f, t.size * f.s * 0.03f, 0x66000000)
                            val fm = tp.fontMetrics
                            cv.nativeCanvas.drawText(t.text, sx(t.pos.x), sy(t.pos.y) - (fm.ascent + fm.descent) / 2f, tp)
                            if (tab == PTab.TEXT && i == sel) {
                                val w = tp.measureText(t.text)
                                val p = android.graphics.Paint().apply { style = Paint.Style.STROKE; strokeWidth = 2f * d; color = 0xFFFFFFFF.toInt() }
                                val base = sy(t.pos.y) - (fm.ascent + fm.descent) / 2f
                                cv.nativeCanvas.drawRect(sx(t.pos.x) - w / 2f - 6 * d, base + fm.ascent - 4 * d, sx(t.pos.x) + w / 2f + 6 * d, base + fm.descent + 4 * d, p)
                            }
                        }
                    }
                    // затемнение вне рамки и сама рамка
                    val full = crop.left <= 0.5f && crop.top <= 0.5f && crop.right >= work.width - 0.5f && crop.bottom >= work.height - 0.5f
                    if (!full || tab == PTab.CROP) {
                        val dim = Color.Black.copy(alpha = if (tab == PTab.CROP) 0.55f else 0.4f)
                        val l = sx(crop.left); val t = sy(crop.top); val r = sx(crop.right); val b = sy(crop.bottom)
                        drawRect(dim, Offset(f.ox, f.oy), Size(iw.toFloat(), t - f.oy))
                        drawRect(dim, Offset(f.ox, b), Size(iw.toFloat(), f.oy + ih - b))
                        drawRect(dim, Offset(f.ox, t), Size(l - f.ox, b - t))
                        drawRect(dim, Offset(r, t), Size(f.ox + iw - r, b - t))
                        if (tab == PTab.CROP) {
                            val line = Color.White
                            drawRect(line, Offset(l, t), Size(r - l, b - t), style = Stroke(2f * d))
                            if (cropDrag) for (k in 1..2) {
                                val gx = l + (r - l) * k / 3f; val gy = t + (b - t) * k / 3f
                                drawLine(line.copy(alpha = 0.45f), Offset(gx, t), Offset(gx, b), 1f * d)
                                drawLine(line.copy(alpha = 0.45f), Offset(l, gy), Offset(r, gy), 1f * d)
                            }
                            val a = 22f * d; val w = 5f * d
                            for ((cx, cy, dx, dy) in listOf(listOf(l, t, 1f, 1f), listOf(r, t, -1f, 1f), listOf(l, b, 1f, -1f), listOf(r, b, -1f, -1f))) {
                                drawLine(line, Offset(cx, cy), Offset(cx + dx * a, cy), w)
                                drawLine(line, Offset(cx, cy), Offset(cx, cy + dy * a), w)
                            }
                        }
                    }
                }

                // --- нижняя часть: настройки вкладки
                Crossfade(tab, modifier = Modifier.fillMaxWidth().height(150.dp), animationSpec = tween(160), label = "ptab") { pt ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (pt) {
                        PTab.CROP -> {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                PChip(false, { rotate() }, trOr("photo_rotate", "Повернуть"))
                                PChip(false, { flip() }, trOr("photo_flip", "Отразить"))
                                PChip(ratio == 0f, { ratio = 0f }, trOr("photo_free", "Свободно"))
                                val bwR = work.width.toFloat() / work.height
                                for ((label, r) in listOf(trOr("photo_orig", "Исходное") to bwR, "1:1" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f, "3:2" to 1.5f, "2:3" to 2f / 3f, "16:9" to 16f / 9f, "9:16" to 9f / 16f)) {
                                    PChip(ratio > 0f && abs(ratio - r) < 0.001f, { setRatio(r) }, label)
                                }
                            }
                        }
                        PTab.ADJUST -> {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for ((k, name) in ImageAdjust.filters) PChip(filter == k, { filter = k }, trOr("imgf_$k", name))
                            }
                            val names = listOf(trOr("img_bright", "Яркость"), trOr("img_contrast", "Контраст"), trOr("img_sat", "Насыщенность"), trOr("photo_warm", "Тепло"), trOr("img_hue", "Оттенок"), trOr("photo_fade", "Выцветание"))
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for ((i, nm) in names.withIndex()) PChip(param == i, { param = i }, nm)
                                PChip(false, { resetFx() }, trOr("photo_reset", "Сбросить"))
                            }
                            val value = when (param) { 0 -> bright; 1 -> contrast; 2 -> sat; 3 -> warm; 4 -> hue; else -> fade }
                            val range = when (param) { 0 -> -1f..1f; 1 -> 0f..2f; 2 -> 0f..2f; 3 -> -1f..1f; 4 -> -180f..180f; else -> 0f..1f }
                            val shown = when (param) { 4 -> "${value.roundToInt()}"; 0, 3 -> "${(value * 100).roundToInt()}"; else -> "${(value * 100).roundToInt()}%" }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PSlider(value.coerceIn(range.start, range.endInclusive), range, when (param) { 1, 2 -> 1f; 5 -> null; else -> 0f }, { v ->
                                    when (param) { 0 -> bright = v; 1 -> contrast = v; 2 -> sat = v; 3 -> warm = v; 4 -> hue = v; else -> fade = v }
                                }, Modifier.weight(1f))
                                Text(shown, color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(48.dp))
                            }
                        }
                        PTab.DRAW -> {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                for (c in PHOTO_COLORS) PhotoDot(c, penColor == c) { penColor = c }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(trOr("pen_brush", "Кисть"), color = Color.White, style = MaterialTheme.typography.labelLarge)
                                PSlider(penWidth, 1f..40f, null, { penWidth = it }, Modifier.weight(1f))
                                PChip(false, { if (strokes.isNotEmpty()) strokes.removeAt(strokes.size - 1) }, trOr("pen_undo", "Отменить"), enabled = strokes.isNotEmpty())
                            }
                        }
                        PTab.TEXT -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(value = textInput, onValueChange = { textInput = it }, singleLine = true, shape = github.qwenz.vexel.ui.theme.DsShape.field, modifier = Modifier.weight(1f), label = { Text(trOr("photo_text", "Текст")) })
                                val addText = {
                                    if (textInput.isNotBlank()) {
                                        texts.add(PText(textInput.trim(), textColor, Offset(crop.left + crop.width / 2f, crop.top + crop.height / 2f), 60f * unit))
                                        sel = texts.size - 1; textInput = ""
                                    }
                                }
                                if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) github.qwenz.vexel.ui.common.QIconButton(Ico.Add, addText, selected = true, size = 48.dp)
                                else Box(
                                    Modifier.size(48.dp).clip(CircleShape).background(scheme.primary).clickable(onClick = addText),
                                    contentAlignment = Alignment.Center,
                                ) { QIcon(Ico.Add, tint = scheme.onPrimary, size = 24.dp) }
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                for (c in PHOTO_COLORS) PhotoDot(c, textColor == c) {
                                    textColor = c
                                    if (sel in texts.indices) { val t = texts[sel]; texts[sel] = PText(t.text, c, t.pos, t.size) }
                                }
                                if (sel in texts.indices) {
                                    PChip(false, { val t = texts[sel]; texts[sel] = PText(t.text, t.color, t.pos, t.size * 1.2f) }, "A+")
                                    PChip(false, { val t = texts[sel]; texts[sel] = PText(t.text, t.color, t.pos, t.size / 1.2f) }, "A-")
                                    PChip(false, { texts.removeAt(sel); sel = -1 }, trOr("act_delete", "Удалить"))
                                }
                            }
                        }
                    }
                }
                }

                // --- вкладки
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    val tabs = listOf(
                        Triple(PTab.CROP, Ico.Fit, trOr("photo_tab_crop", "Обрезка")),
                        Triple(PTab.ADJUST, Ico.Style, trOr("photo_tab_color", "Цвет")),
                        Triple(PTab.DRAW, Ico.Edit, trOr("photo_tab_draw", "Рисунок")),
                        Triple(PTab.TEXT, Ico.Text, trOr("photo_tab_text", "Текст")),
                    )
                    for ((t, ico, name) in tabs) {
                        val on = tab == t
                        val bg by animateColorAsState(if (on) PCHIP else Color.Transparent, tween(180), label = "ptabBg")
                        val fg by animateColorAsState(if (on) scheme.primary else PGRAY, tween(180), label = "ptabFg")
                        if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) github.qwenz.vexel.ui.common.GlasmioTap({ tab = t }, Modifier.width(80.dp), selected = on) {
                            Column(Modifier.padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                val tint = androidx.compose.material3.LocalContentColor.current
                                QIcon(ico, tint = tint, size = 24.dp)
                                Text(name, color = tint, style = MaterialTheme.typography.labelSmall)
                            }
                        } else Column(
                            Modifier.width(80.dp).clip(adaptiveShape(16.dp)).background(bg).clickable { tab = t }.padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            QIcon(ico, tint = fg, size = 24.dp)
                            Text(name, color = fg, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            if (saving) {
                Box(
                    Modifier.fillMaxSize().background(Color(0x99000000)).pointerInput(Unit) {
                        awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) io.github.neoruaa.glasmio.scaffold.GlasmioProgressIndicator(color = Color.White)
                    else CircularProgressIndicator(color = Color.White)
                }
            }
        }
        }
    }
}

/** Редактор фото всегда тёмный: в Glasmio - своя тёмная тема, фон для стекла и меню правки в этом окне. */
@Composable
private fun PhotoGlass(content: @Composable () -> Unit) {
    if (!github.qwenz.vexel.ui.common.UiStyle.glasmioOn) content()
    else io.github.neoruaa.glasmio.core.GlasmioTheme(isDark = true) {
        io.github.neoruaa.glasmio.glass.GlasmioBackdropHost(sampledColor = PBG, modifier = Modifier.fillMaxSize()) {
            io.github.neoruaa.glasmio.ui.GlasmioTextSelectionHost(Modifier.fillMaxSize()) { content() }
        }
    }
}

@Composable
private fun PhotoDot(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(if (selected) 38.dp else 32.dp).clip(CircleShape).background(Color(color))
            .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color(0x66FFFFFF), CircleShape)
            .clickable(onClick = onClick),
    )
}
