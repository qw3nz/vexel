package github.qwenz.vexel.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.icons.SfIcon

/** Набор иконок, нарисованных кодом (без зависимости от material-icons). Сетка 24x24. */
enum class Ico {
    Back, Add, Close, Undo, Redo, Layers, Style, Align, Multi, Duplicate, Delete, Lock, Unlock, Eye, EyeOff, More,
    Forward, Backward, Group, Ungroup, Mask, AlignLeft, AlignHCenter, AlignRight, AlignTop, AlignVCenter, AlignBottom,
    DistributeH, DistributeV, SameWidth, SameHeight, Grid, Guides, Export, Edit, Settings, Text, Rect, Ellipse,
    Shapes, Check, Fit, Select, Components,
    Search, List, Import,
    Font, FontSize, Fill, Stroke, Opacity, Corner,
    Image, Bool, BoolUnion, BoolDiff, BoolIntersect, BoolExclude, BoolCombine, BoolDivide, BoolFlatten,
    Pipette, Screens, Code, Gradient, Shadow, Blur, Play, Stop,
    Home, Folder, Apps,
    ChevronDown, ChevronRight, Front, SendBack, Rotate90, NearMe,
    Copy, Cut, Paste, SaveComp, Project, Verify,
    ToStart, Loop, Replay, Minus, Key, KeyFilled, Pin,
}

@Composable
fun QIcon(ico: Ico, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp = 24.dp, fill: Float = -1f) {
    if (UiStyle.glasmioOn) {
        // Glasmio: настоящие SF Symbols; свои значки остаются только там, где подходящего символа нет (булевы операции)
        val symbol = sfSymbolName(ico, filled = fill > 0.5f)
        if (symbol != null) {
            SymbolIcon(symbol, tint, modifier, size)
            return
        }
    }
    val ctx = LocalContext.current
    val glyph = if (UiIcons.useAssets && !UiStyle.ios && fill < 0f) remember(ico) { UiIcons.path(ctx, ico) } else null
    Canvas(modifier.size(size)) {
        if (glyph != null) {
            // скруглённый набор в assets/ui/icons.json: контур в сетке 960 со смещением вверх на 960
            val k = this.size.width / 960f
            withTransform({ scale(k, k, Offset.Zero); translate(0f, 960f) }) { drawPath(glyph, tint) }
        } else { paintIcon(ico, tint, if (fill > 0.01f) fill else 0f); if (fill > 0.01f) paintFilled(ico, tint, fill) }
    }
}

/**
 * SF Symbol в пропорциях iOS: начертание Medium и кегль 17 на слот 24. Слот у Glasmio берётся чуть больше [size],
 * чтобы широкие значки (глаз, палитра, «Aa») не ужимались под квадрат и не выглядели мелкими буквами.
 * [size] - место, которое значок занимает в раскладке. Системный масштаб шрифта на значки не влияет.
 */
@Composable
fun SymbolIcon(name: String, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, description: String? = null) {
    val fontSize = with(LocalDensity.current) { (size * (17f / 24f)).toSp() }
    val slot = size * 1.2f
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        SfIcon(name, description, Modifier.requiredSize(slot), tint = tint, size = slot, fontSize = fontSize, weight = FontWeight.Medium)
    }
}

/** Имя SF Symbol для значка; null - рисуем свой значок. */
private fun sfSymbolName(ico: Ico, filled: Boolean): String? = when (ico) {
    Ico.Back -> "chevron.backward"
    Ico.Add -> "plus"
    Ico.Close -> "xmark"
    Ico.Undo -> "arrow.uturn.backward"
    Ico.Redo -> "arrow.uturn.forward"
    Ico.Layers -> "square.3.layers.3d"
    Ico.Style -> if (filled) "paintpalette.fill" else "paintpalette"
    Ico.Align -> "align.horizontal.left"
    Ico.Multi -> "checklist"
    Ico.Duplicate -> "plus.square.on.square"
    Ico.Copy -> "doc.on.doc"
    Ico.Cut -> "scissors"
    Ico.Paste -> "doc.on.clipboard"
    Ico.SaveComp -> "plus.square.dashed"
    Ico.Project -> "slider.horizontal.3"
    Ico.Verify -> "checkmark.seal"
    Ico.Delete -> if (filled) "trash.fill" else "trash"
    Ico.Lock -> if (filled) "lock.fill" else "lock"
    Ico.Unlock -> if (filled) "lock.open.fill" else "lock.open"
    Ico.Eye -> if (filled) "eye.fill" else "eye"
    Ico.EyeOff -> if (filled) "eye.slash.fill" else "eye.slash"
    Ico.More -> "ellipsis"
    Ico.Forward -> "square.2.layers.3d.top.filled"
    Ico.Backward -> "square.2.layers.3d.bottom.filled"
    Ico.Front -> "square.3.layers.3d.top.filled"
    Ico.SendBack -> "square.3.layers.3d.bottom.filled"
    Ico.Group -> "rectangle.3.group"
    Ico.Ungroup -> "square.on.square.dashed"
    Ico.Mask -> "circle.dashed"
    Ico.AlignLeft -> "align.horizontal.left"
    Ico.AlignHCenter -> "align.horizontal.center"
    Ico.AlignRight -> "align.horizontal.right"
    Ico.AlignTop -> "align.vertical.top"
    Ico.AlignVCenter -> "align.vertical.center"
    Ico.AlignBottom -> "align.vertical.bottom"
    Ico.DistributeH -> "distribute.horizontal.center"
    Ico.DistributeV -> "distribute.vertical.center"
    Ico.SameWidth -> "arrow.left.and.right"
    Ico.SameHeight -> "arrow.up.and.down"
    Ico.Grid -> "grid"
    Ico.Guides -> "ruler"
    Ico.Export -> "square.and.arrow.up"
    Ico.Edit -> "pencil"
    Ico.Settings -> if (filled) "gearshape.fill" else "gearshape"
    Ico.Text -> "textformat"
    Ico.Rect -> "rectangle"
    Ico.Ellipse -> "circle"
    Ico.Shapes -> "square.on.circle"
    Ico.Check -> "checkmark"
    Ico.Fit -> "arrow.down.forward.and.arrow.up.backward"
    Ico.Select, Ico.NearMe -> "cursorarrow"
    Ico.Components -> "square.grid.2x2"
    Ico.Search -> "magnifyingglass"
    Ico.List -> "list.bullet"
    Ico.Import -> "square.and.arrow.down"
    Ico.Font -> "character"
    Ico.FontSize -> "textformat.size"
    Ico.Fill -> "drop.fill"
    Ico.Stroke -> "pencil.line"
    Ico.Opacity -> "circle.lefthalf.filled"
    Ico.Corner -> "app"
    Ico.Image -> "photo"
    Ico.Pipette -> "eyedropper"
    Ico.Screens -> "rectangle.on.rectangle"
    Ico.Code -> "chevron.left.forwardslash.chevron.right"
    Ico.Gradient -> "square.tophalf.filled"
    Ico.Shadow -> "shadow"
    Ico.Blur -> "camera.filters"
    Ico.Play -> "play.fill"
    Ico.Stop -> "stop.fill"
    Ico.Home -> if (filled) "house.fill" else "house"
    Ico.Folder -> if (filled) "folder.fill" else "folder"
    Ico.Apps -> "square.grid.3x3"
    Ico.ChevronDown -> "chevron.down"
    Ico.ChevronRight -> "chevron.right"
    Ico.Rotate90 -> "rotate.right"
    Ico.ToStart -> "backward.end.fill"
    Ico.Loop -> "repeat"
    Ico.Replay -> "arrow.clockwise"
    Ico.Minus -> "minus"
    Ico.Pin -> "pin"
    Ico.Key -> "diamond"
    Ico.KeyFilled -> "diamond.fill"
    Ico.Bool, Ico.BoolUnion, Ico.BoolDiff, Ico.BoolIntersect, Ico.BoolExclude,
    Ico.BoolCombine, Ico.BoolDivide, Ico.BoolFlatten -> null
}

/**
 * Иконки интерфейса из файла assets/ui/icons.json (имя иконки -> контур SVG, сетка Material Symbols Rounded 960).
 * Файл читается один раз, каждый контур разбирается при первом показе и кэшируется. Если иконки нет в файле или файл не открылся,
 * QIcon рисует прежнюю иконку кодом (paintIcon), так что ничего не пропадает.
 */
object UiIcons {
    /** Включено в настройках; по умолчанию выключено (прежние иконки). */
    var useAssets by androidx.compose.runtime.mutableStateOf(false)
    private var json: org.json.JSONObject? = null
    private var loaded = false
    private val cache = HashMap<Ico, Path?>()

    @Synchronized
    fun path(context: android.content.Context, ico: Ico): Path? {
        if (cache.containsKey(ico)) return cache[ico]
        if (!loaded) {
            loaded = true
            json = runCatching { org.json.JSONObject(context.applicationContext.assets.open("ui/icons.json").bufferedReader().use { it.readText() }) }.getOrNull()
        }
        val d = json?.optString(ico.name, "").orEmpty()
        val p = if (d.isEmpty()) null else runCatching { PathParser().parsePathString(d).toPath() }.getOrNull()
        cache[ico] = p
        return p
    }
}

/**
 * Залитый вариант значка вкладки: поверх контура плавно проявляется заливка ([k] от 0 до 1).
 * Есть у Home, Folder и Settings; у остальных значков заливки нет.
 */
private fun DrawScope.paintFilled(ico: Ico, color: Color, k: Float) {
    val u = size.width / 24f
    val c = color.copy(alpha = color.alpha * k.coerceIn(0f, 1f))
    when (ico) {
        Ico.Home -> {
            val p = Path()
            p.fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            p.moveTo(4f * u, 11f * u); p.lineTo(12f * u, 4f * u); p.lineTo(20f * u, 11f * u); p.lineTo(20f * u, 19f * u)
            p.cubicTo(20f * u, 19.6f * u, 19.6f * u, 20f * u, 19f * u, 20f * u); p.lineTo(5f * u, 20f * u)
            p.cubicTo(4.4f * u, 20f * u, 4f * u, 19.6f * u, 4f * u, 19f * u); p.close()
            p.moveTo(10f * u, 20f * u); p.lineTo(10f * u, 14f * u); p.lineTo(14f * u, 14f * u); p.lineTo(14f * u, 20f * u); p.close()
            drawPath(p, c)
        }
        Ico.Folder -> {
            val p = Path()
            p.moveTo(3f * u, 7f * u); p.cubicTo(3f * u, 5.9f * u, 3.9f * u, 5f * u, 5f * u, 5f * u); p.lineTo(9.5f * u, 5f * u); p.lineTo(12f * u, 7.5f * u); p.lineTo(19f * u, 7.5f * u)
            p.cubicTo(20.1f * u, 7.5f * u, 21f * u, 8.4f * u, 21f * u, 9.5f * u); p.lineTo(21f * u, 17f * u); p.cubicTo(21f * u, 18.1f * u, 20.1f * u, 19f * u, 19f * u, 19f * u); p.lineTo(5f * u, 19f * u)
            p.cubicTo(3.9f * u, 19f * u, 3f * u, 18.1f * u, 3f * u, 17f * u); p.close()
            drawPath(p, c)
        }
        Ico.Settings -> {
            drawCircle(c, (2.6f + 1.4f * k) * u, Offset(9f * u, 7f * u))
            drawCircle(c, (2.6f + 1.4f * k) * u, Offset(15f * u, 17f * u))
        }
        else -> {}
    }
}

/** Значки, у которых тело (прямоугольник или круг) можно залить целиком без потери деталей. */
private val FILLABLE = setOf(Ico.Lock, Ico.Unlock, Ico.Rect, Ico.Ellipse, Ico.Duplicate, Ico.Multi, Ico.Search, Ico.Components)

private fun DrawScope.paintIcon(ico: Ico, color: Color, fk: Float = 0f) {
    val u = size.width / 24f
    val st = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun ln(a: Float, b: Float, c: Float, d: Float) =
        drawLine(color, Offset(a * u, b * u), Offset(c * u, d * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
    fun rc(x: Float, y: Float, w: Float, h: Float, r: Float = 1.5f, fill: Boolean = false) {
        if (fk > 0.01f && !fill && ico in FILLABLE)
            drawRoundRect(color.copy(alpha = color.alpha * fk.coerceAtMost(1f)), Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u), style = Fill)
        drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u), style = if (fill) Fill else st)
    }
    fun cr(x: Float, y: Float, r: Float, fill: Boolean = false) {
        if (fk > 0.01f && !fill && ico in FILLABLE)
            drawCircle(color.copy(alpha = color.alpha * fk.coerceAtMost(1f)), r * u, Offset(x * u, y * u), style = Fill)
        drawCircle(color, r * u, Offset(x * u, y * u), style = if (fill) Fill else st)
    }
    fun pth(fill: Boolean = false, build: Path.(Float) -> Unit) {
        val p = Path(); p.build(u); drawPath(p, color, style = if (fill) Fill else st)
    }
    fun Path.m(u: Float, x: Float, y: Float) = moveTo(x * u, y * u)
    fun Path.l(u: Float, x: Float, y: Float) = lineTo(x * u, y * u)
    fun Path.c(u: Float, a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) =
        cubicTo(a * u, b * u, c * u, d * u, e * u, f * u)

    when (ico) {
        Ico.Play -> pth(true) { u -> m(u, 8f, 5f); l(u, 19f, 12f); l(u, 8f, 19f); close() }
        Ico.Stop -> rc(6f, 6f, 12f, 12f, 2.5f, true)
        Ico.Back -> { ln(19f, 12f, 5f, 12f); ln(11f, 6f, 5f, 12f); ln(11f, 18f, 5f, 12f) }
        Ico.Add -> { ln(12f, 5f, 12f, 19f); ln(5f, 12f, 19f, 12f) }
        Ico.Close -> { ln(6f, 6f, 18f, 18f); ln(18f, 6f, 6f, 18f) }
        Ico.Undo -> {
            ln(5f, 12f, 9f, 8f); ln(5f, 12f, 9f, 16f)
            pth { u -> m(u, 6f, 12f); l(u, 13f, 12f); c(u, 17f, 12f, 19f, 14.5f, 19f, 18f) }
        }
        Ico.Redo -> {
            ln(19f, 12f, 15f, 8f); ln(19f, 12f, 15f, 16f)
            pth { u -> m(u, 18f, 12f); l(u, 11f, 12f); c(u, 7f, 12f, 5f, 14.5f, 5f, 18f) }
        }
        Ico.Layers -> {
            pth { u -> m(u, 12f, 4f); l(u, 21f, 9f); l(u, 12f, 14f); l(u, 3f, 9f); close() }
            pth { u -> m(u, 3f, 13f); l(u, 12f, 18f); l(u, 21f, 13f) }
        }
        Ico.Style -> {
            ln(4f, 7f, 20f, 7f); ln(4f, 12f, 20f, 12f); ln(4f, 17f, 20f, 17f)
            cr(8f, 7f, 2.3f, true); cr(16f, 12f, 2.3f, true); cr(10f, 17f, 2.3f, true)
        }
        Ico.Align -> { ln(4f, 3f, 4f, 21f); rc(7f, 6f, 13f, 4f); rc(7f, 14f, 8f, 4f) }
        Ico.Multi -> { rc(3.5f, 3.5f, 12f, 12f, 3f); rc(9f, 9f, 11.5f, 11.5f, 3f) }
        Ico.Duplicate -> {
            rc(9f, 9f, 11f, 11f, 2.5f)
            pth { u -> m(u, 5f, 15f); l(u, 5f, 6f); c(u, 5f, 4.8f, 5.8f, 4f, 7f, 4f); l(u, 15f, 4f) }
        }
        Ico.Copy -> {
            rc(8f, 8f, 12f, 13f, 2.5f)
            pth { u -> m(u, 16f, 4f); l(u, 6f, 4f); c(u, 4.8f, 4f, 4f, 4.8f, 4f, 6f); l(u, 4f, 17f) }
        }
        Ico.Cut -> {
            cr(6.5f, 17.5f, 2.8f); cr(17.5f, 17.5f, 2.8f)
            ln(8.3f, 15.4f, 17.5f, 4f); ln(15.7f, 15.4f, 6.5f, 4f)
        }
        Ico.Paste -> {
            pth { u -> m(u, 8f, 5f); l(u, 5f, 5f); l(u, 5f, 21f); l(u, 19f, 21f); l(u, 19f, 5f); l(u, 16f, 5f) }
            rc(8f, 3f, 8f, 4f, 1.5f); ln(9f, 12f, 15f, 12f); ln(9f, 16f, 15f, 16f)
        }
        Ico.SaveComp -> {
            pth { u -> m(u, 12f, 3f); l(u, 21f, 12f); l(u, 12f, 21f); l(u, 3f, 12f); close() }
            ln(12f, 8.5f, 12f, 15.5f); ln(8.5f, 12f, 15.5f, 12f)
        }
        Ico.Project -> {
            rc(3f, 3f, 18f, 18f, 3f); ln(3f, 9f, 21f, 9f); ln(9f, 9f, 9f, 21f)
        }
        Ico.Verify -> {
            cr(12f, 12f, 9f); ln(7.8f, 12.2f, 10.8f, 15.2f); ln(10.8f, 15.2f, 16.4f, 9.4f)
        }
        Ico.Delete -> {
            ln(4f, 7f, 20f, 7f)
            pth { u -> m(u, 9f, 7f); l(u, 9f, 4.5f); l(u, 15f, 4.5f); l(u, 15f, 7f) }
            pth { u -> m(u, 6.5f, 7f); l(u, 7.5f, 19.5f); l(u, 16.5f, 19.5f); l(u, 17.5f, 7f) }
            ln(10f, 11f, 10f, 16f); ln(14f, 11f, 14f, 16f)
        }
        Ico.Lock -> {
            rc(5.5f, 11f, 13f, 9f, 2.5f)
            pth { u -> m(u, 8f, 11f); l(u, 8f, 8f); c(u, 8f, 2.5f, 16f, 2.5f, 16f, 8f); l(u, 16f, 11f) }
        }
        Ico.Unlock -> {
            rc(5.5f, 11f, 13f, 9f, 2.5f)
            pth { u -> m(u, 8f, 11f); l(u, 8f, 8f); c(u, 8f, 2.5f, 16f, 2.5f, 16f, 6.5f) }
        }
        Ico.Eye -> {
            pth { u -> m(u, 2f, 12f); c(u, 5f, 6f, 19f, 6f, 22f, 12f); c(u, 19f, 18f, 5f, 18f, 2f, 12f); close() }
            cr(12f, 12f, 3f)
        }
        Ico.EyeOff -> {
            pth { u -> m(u, 2f, 12f); c(u, 5f, 6f, 19f, 6f, 22f, 12f); c(u, 19f, 18f, 5f, 18f, 2f, 12f); close() }
            cr(12f, 12f, 3f); ln(4f, 4f, 20f, 20f)
        }
        Ico.More -> { cr(12f, 5f, 1.9f, true); cr(12f, 12f, 1.9f, true); cr(12f, 19f, 1.9f, true) }
        Ico.Forward -> { ln(12f, 19f, 12f, 6f); ln(6.5f, 11f, 12f, 5.5f); ln(17.5f, 11f, 12f, 5.5f); ln(6f, 21f, 18f, 21f) }
        Ico.Backward -> { ln(12f, 5f, 12f, 18f); ln(6.5f, 13f, 12f, 18.5f); ln(17.5f, 13f, 12f, 18.5f); ln(6f, 3f, 18f, 3f) }
        Ico.Mask -> { rc(3f, 3f, 18f, 18f, 3f); cr(12f, 12f, 5f, true) }
        Ico.Group -> { rc(3f, 3f, 18f, 18f, 3f); rc(7f, 7f, 4f, 4f, 1f); rc(13f, 13f, 4f, 4f, 1f) }
        Ico.Ungroup -> { rc(3f, 3f, 8f, 8f, 2f); rc(13f, 13f, 8f, 8f, 2f) }
        Ico.AlignLeft -> { ln(4f, 3f, 4f, 21f); rc(7f, 6f, 13f, 4f); rc(7f, 14f, 8f, 4f) }
        Ico.AlignHCenter -> { ln(12f, 3f, 12f, 21f); rc(5f, 6f, 14f, 4f); rc(8f, 14f, 8f, 4f) }
        Ico.AlignRight -> { ln(20f, 3f, 20f, 21f); rc(4f, 6f, 13f, 4f); rc(9f, 14f, 8f, 4f) }
        Ico.AlignTop -> { ln(3f, 4f, 21f, 4f); rc(6f, 7f, 4f, 13f); rc(14f, 7f, 4f, 8f) }
        Ico.AlignVCenter -> { ln(3f, 12f, 21f, 12f); rc(6f, 5f, 4f, 14f); rc(14f, 8f, 4f, 8f) }
        Ico.AlignBottom -> { ln(3f, 20f, 21f, 20f); rc(6f, 4f, 4f, 13f); rc(14f, 9f, 4f, 8f) }
        Ico.DistributeH -> { ln(4f, 3f, 4f, 21f); ln(20f, 3f, 20f, 21f); rc(9.5f, 7f, 5f, 10f) }
        Ico.DistributeV -> { ln(3f, 4f, 21f, 4f); ln(3f, 20f, 21f, 20f); rc(7f, 9.5f, 10f, 5f) }
        Ico.SameWidth -> { rc(3f, 4f, 18f, 5f); rc(3f, 15f, 18f, 5f); ln(12f, 10.5f, 12f, 13.5f) }
        Ico.SameHeight -> { rc(4f, 3f, 5f, 18f); rc(15f, 3f, 5f, 18f); ln(10.5f, 12f, 13.5f, 12f) }
        Ico.Grid -> { rc(4f, 4f, 16f, 16f, 2f); ln(9.3f, 4f, 9.3f, 20f); ln(14.7f, 4f, 14.7f, 20f); ln(4f, 9.3f, 20f, 9.3f); ln(4f, 14.7f, 20f, 14.7f) }
        Ico.Guides -> { ln(12f, 3f, 12f, 8f); ln(12f, 16f, 12f, 21f); ln(3f, 12f, 8f, 12f); ln(16f, 12f, 21f, 12f); cr(12f, 12f, 2.5f, true) }
        Ico.Export -> {
            pth { u -> m(u, 5f, 13f); l(u, 5f, 19f); l(u, 19f, 19f); l(u, 19f, 13f) }
            ln(12f, 15f, 12f, 4f); ln(8f, 8f, 12f, 4f); ln(16f, 8f, 12f, 4f)
        }
        Ico.Edit -> {
            pth { u -> m(u, 4f, 20f); l(u, 5f, 15f); l(u, 16f, 4f); l(u, 20f, 8f); l(u, 9f, 19f); close() }
            ln(14f, 6f, 18f, 10f)
        }
        Ico.Settings -> { ln(4f, 7f, 20f, 7f); ln(4f, 17f, 20f, 17f); cr(9f, 7f, 2.6f, true); cr(15f, 17f, 2.6f, true) }
        Ico.Text -> { ln(5f, 6f, 19f, 6f); ln(12f, 6f, 12f, 19f); ln(9f, 19f, 15f, 19f) }
        Ico.Rect -> rc(4f, 6f, 16f, 12f, 3f)
        Ico.Ellipse -> cr(12f, 12f, 8f)
        Ico.Shapes -> {
            pth { u -> m(u, 7f, 3.5f); l(u, 11.5f, 11f); l(u, 2.5f, 11f); close() }
            cr(16.5f, 7.5f, 4f); rc(3.5f, 14f, 7f, 7f, 2f)
            pth { u -> m(u, 14f, 20f); c(u, 14f, 16f, 20f, 16f, 20f, 20f); close() }
        }
        Ico.Check -> pth { u -> m(u, 5f, 12.5f); l(u, 10f, 17.5f); l(u, 19f, 7f) }
        Ico.ChevronDown -> pth { u -> m(u, 6f, 9f); l(u, 12f, 15f); l(u, 18f, 9f) }
        Ico.ChevronRight -> pth { u -> m(u, 9f, 6f); l(u, 15f, 12f); l(u, 9f, 18f) }
        Ico.Fit -> {
            pth { u -> m(u, 4f, 9f); l(u, 4f, 4f); l(u, 9f, 4f) }
            pth { u -> m(u, 15f, 4f); l(u, 20f, 4f); l(u, 20f, 9f) }
            pth { u -> m(u, 20f, 15f); l(u, 20f, 20f); l(u, 15f, 20f) }
            pth { u -> m(u, 9f, 20f); l(u, 4f, 20f); l(u, 4f, 15f) }
        }
        Ico.NearMe -> pth { u -> m(u, 3f, 11f); l(u, 21f, 3f); l(u, 13f, 21f); l(u, 11f, 13f); close() }
        Ico.Select -> pth { u -> m(u, 5f, 3f); l(u, 19f, 12f); l(u, 12f, 13.5f); l(u, 9f, 20f); close() }
        Ico.Search -> { cr(10.5f, 10.5f, 6f); ln(15f, 15f, 20f, 20f) }
        Ico.List -> { ln(4f, 6f, 20f, 6f); ln(4f, 12f, 20f, 12f); ln(4f, 18f, 20f, 18f) }
        Ico.Import -> {
            pth { u -> m(u, 5f, 13f); l(u, 5f, 19f); l(u, 19f, 19f); l(u, 19f, 13f) }
            ln(12f, 4f, 12f, 15f); ln(8f, 11f, 12f, 15f); ln(16f, 11f, 12f, 15f)
        }
        Ico.Font -> { ln(3f, 19f, 8.5f, 5f); ln(8.5f, 5f, 14f, 19f); ln(5.2f, 14f, 11.8f, 14f); cr(18f, 16f, 2.8f); ln(20.8f, 13f, 20.8f, 19f) }
        Ico.FontSize -> { ln(2.5f, 19f, 7.5f, 6f); ln(7.5f, 6f, 12.5f, 19f); ln(4.5f, 14f, 10.5f, 14f); ln(15.5f, 9f, 21.5f, 9f); ln(18.5f, 6f, 18.5f, 12f); ln(15.5f, 18f, 21.5f, 18f) }
        Ico.Fill -> pth(true) { u -> m(u, 12f, 3f); c(u, 12f, 3f, 5f, 10.5f, 5f, 15f); c(u, 5f, 18.9f, 8.1f, 21f, 12f, 21f); c(u, 15.9f, 21f, 19f, 18.9f, 19f, 15f); c(u, 19f, 10.5f, 12f, 3f, 12f, 3f); close() }
        Ico.Pipette -> { ln(5f, 19f, 13f, 11f); ln(10f, 6f, 18f, 14f); ln(14f, 4f, 20f, 10f); ln(4f, 20f, 6f, 18f) }
        Ico.Screens -> {
            pth { u -> m(u, 3f, 7f); l(u, 14f, 7f); l(u, 14f, 20f); l(u, 3f, 20f); close() }
            pth { u -> m(u, 9f, 4f); l(u, 20f, 4f); l(u, 20f, 17f); l(u, 17f, 17f) }
        }
        Ico.Code -> { ln(8f, 7f, 3f, 12f); ln(3f, 12f, 8f, 17f); ln(16f, 7f, 21f, 12f); ln(21f, 12f, 16f, 17f); ln(14f, 5f, 10f, 19f) }
        Ico.Gradient -> {
            pth { u -> m(u, 4f, 4f); l(u, 20f, 4f); l(u, 20f, 20f); l(u, 4f, 20f); close() }
            ln(4f, 14f, 14f, 4f); ln(10f, 20f, 20f, 10f)
        }
        Ico.Shadow -> {
            pth { u -> m(u, 4f, 4f); l(u, 15f, 4f); l(u, 15f, 15f); l(u, 4f, 15f); close() }
            ln(19f, 8f, 19f, 19f); ln(19f, 19f, 8f, 19f)
        }
        Ico.Blur -> { ln(4f, 8f, 20f, 8f); ln(6f, 12f, 18f, 12f); ln(8f, 16f, 16f, 16f) }
        Ico.Opacity -> {
            pth { u -> m(u, 12f, 3f); c(u, 12f, 3f, 5f, 10.5f, 5f, 15f); c(u, 5f, 18.9f, 8.1f, 21f, 12f, 21f); c(u, 15.9f, 21f, 19f, 18.9f, 19f, 15f); c(u, 19f, 10.5f, 12f, 3f, 12f, 3f); close() }
            ln(8f, 15f, 16f, 15f)
        }
        Ico.Stroke -> drawCircle(
            color, 8f * u, Offset(12f * u, 12f * u),
            style = Stroke(2f * u, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * u, 3.4f * u))),
        )
        Ico.Corner -> pth { u -> m(u, 4f, 20f); l(u, 4f, 12f); c(u, 4f, 7.6f, 7.6f, 4f, 12f, 4f); l(u, 20f, 4f) }
        Ico.Image -> {
            rc(3f, 4f, 18f, 16f, 3f); cr(9f, 10f, 2f, true)
            pth { u -> m(u, 4f, 18f); l(u, 10f, 13f); l(u, 14f, 17f); l(u, 17f, 14f); l(u, 20f, 17f) }
        }
        Ico.Bool -> { rc(3f, 3f, 12f, 12f, 2.5f); rc(9f, 9f, 12f, 12f, 2.5f) }
        Ico.BoolUnion, Ico.BoolDiff, Ico.BoolIntersect, Ico.BoolExclude -> {
            val a = Path().apply { addRoundRect(RoundRect(3f * u, 3f * u, 15f * u, 15f * u, CornerRadius(2.5f * u))) }
            val b = Path().apply { addOval(Rect(9f * u, 9f * u, 21f * u, 21f * u)) }
            val op = when (ico) {
                Ico.BoolUnion -> PathOperation.Union
                Ico.BoolDiff -> PathOperation.Difference
                Ico.BoolIntersect -> PathOperation.Intersect
                else -> PathOperation.Xor
            }
            drawPath(Path.combine(op, a, b), color)
            drawPath(a, color.copy(alpha = 0.55f), style = Stroke(1.2f * u))
            drawPath(b, color.copy(alpha = 0.55f), style = Stroke(1.2f * u))
        }
        Ico.BoolCombine -> { rc(3f, 3f, 9f, 9f, 2f, true); cr(16.5f, 16.5f, 4.5f, true); ln(10f, 10f, 14f, 14f) }
        Ico.BoolDivide -> {
            val a = Path().apply { addRoundRect(RoundRect(3f * u, 3f * u, 15f * u, 15f * u, CornerRadius(2.5f * u))) }
            val b = Path().apply { addOval(Rect(9f * u, 9f * u, 21f * u, 21f * u)) }
            drawPath(Path.combine(PathOperation.Difference, a, b), color)
            drawPath(Path.combine(PathOperation.Difference, b, a), color)
            drawPath(Path.combine(PathOperation.Intersect, a, b), color.copy(alpha = 0.45f))
        }
        Ico.BoolFlatten -> { rc(3f, 3f, 12f, 12f, 2.5f); rc(9f, 9f, 12f, 12f, 2.5f, true) }
        Ico.Components -> { rc(3f, 3f, 8f, 8f, 2f); rc(13f, 3f, 8f, 8f, 4f); cr(7f, 17f, 4f); rc(13f, 13f, 8f, 8f, 1f) }
        Ico.Home -> {
            pth { u -> m(u, 4f, 11f); l(u, 12f, 4f); l(u, 20f, 11f); l(u, 20f, 19f); c(u, 20f, 19.6f, 19.6f, 20f, 19f, 20f); l(u, 5f, 20f); c(u, 4.4f, 20f, 4f, 19.6f, 4f, 19f); close() }
            pth { u -> m(u, 10f, 20f); l(u, 10f, 14f); l(u, 14f, 14f); l(u, 14f, 20f) }
        }
        Ico.Folder -> {
            pth { u ->
                m(u, 3f, 7f); c(u, 3f, 5.9f, 3.9f, 5f, 5f, 5f); l(u, 9.5f, 5f); l(u, 12f, 7.5f); l(u, 19f, 7.5f)
                c(u, 20.1f, 7.5f, 21f, 8.4f, 21f, 9.5f); l(u, 21f, 17f); c(u, 21f, 18.1f, 20.1f, 19f, 19f, 19f); l(u, 5f, 19f)
                c(u, 3.9f, 19f, 3f, 18.1f, 3f, 17f); close()
            }
        }
        Ico.Apps -> {
            for (ix in 0..2) for (iy in 0..2) cr(6f + ix * 6f, 6f + iy * 6f, 1.6f, true)
        }
        Ico.Front -> {
            // передний слой залит, задний виден уголком
            rc(4f, 4f, 11f, 11f, 2.5f, true)
            pth { u -> m(u, 10f, 19.5f); l(u, 19.5f, 19.5f); l(u, 19.5f, 10f) }
        }
        Ico.SendBack -> {
            // задний слой внизу справа залит
            rc(4f, 4f, 11f, 11f, 2.5f)
            pth { u -> m(u, 10f, 19.5f); l(u, 19.5f, 19.5f); l(u, 19.5f, 10f) }
            rc(9.5f, 9.5f, 10f, 10f, 2f, true)
        }
        Ico.Rotate90 -> {
            drawArc(
                color, startAngle = -60f, sweepAngle = 300f, useCenter = false,
                topLeft = Offset(4.5f * u, 4.5f * u), size = Size(15f * u, 15f * u),
                style = Stroke(2f * u, cap = StrokeCap.Round),
            )
            ln(12.5f, 4.5f, 17f, 4.5f); ln(17f, 4.5f, 17f, 9f)
        }
        Ico.ToStart -> { ln(6f, 6f, 6f, 18f); pth(true) { u -> m(u, 19f, 6f); l(u, 9f, 12f); l(u, 19f, 18f); close() } }
        Ico.Loop -> {
            pth { u -> m(u, 4f, 11f); l(u, 4f, 9f); c(u, 4f, 7.3f, 5.3f, 6f, 7f, 6f); l(u, 19f, 6f) }
            ln(16f, 3f, 19f, 6f); ln(19f, 6f, 16f, 9f)
            pth { u -> m(u, 20f, 13f); l(u, 20f, 15f); c(u, 20f, 16.7f, 18.7f, 18f, 17f, 18f); l(u, 5f, 18f) }
            ln(8f, 15f, 5f, 18f); ln(5f, 18f, 8f, 21f)
        }
        Ico.Replay -> {
            drawArc(
                color, startAngle = -30f, sweepAngle = 300f, useCenter = false,
                topLeft = Offset(5f * u, 5f * u), size = Size(14f * u, 14f * u), style = st,
            )
            ln(18.1f, 3.5f, 18.1f, 8.5f); ln(18.1f, 8.5f, 13.1f, 8.5f)
        }
        Ico.Minus -> ln(5f, 12f, 19f, 12f)
        Ico.Pin -> { rc(9f, 3f, 6f, 9f, 1f); ln(6f, 13f, 18f, 13f); ln(12f, 13f, 12f, 21f) }
        Ico.Key -> pth { u -> m(u, 12f, 4f); l(u, 20f, 12f); l(u, 12f, 20f); l(u, 4f, 12f); close() }
        Ico.KeyFilled -> pth(true) { u -> m(u, 12f, 3f); l(u, 21f, 12f); l(u, 12f, 21f); l(u, 3f, 12f); close() }
    }
}
