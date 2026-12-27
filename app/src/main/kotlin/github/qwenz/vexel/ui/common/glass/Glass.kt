package github.qwenz.vexel.ui.common

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Не null - значит, стекло живое: берёт фон из записанного слоя (библиотека Backdrop; Android 12+ и включено в настройках). */
val LocalBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/** Слой, в который пишется содержимое экрана под стеклом. [bg] - непрозрачная подложка, чтобы стекло не просвечивало насквозь. */
@Composable
fun rememberGlassBackdrop(bg: Color): LayerBackdrop {
    val onDraw = remember(bg) { { s: ContentDrawScope -> with(s) { drawRect(bg); drawContent() } } }
    return rememberLayerBackdrop(onDraw = onDraw)
}

/** Ставится на содержимое экрана: оно рисуется как обычно, а копия пишется в [backdrop] для стекла. */
fun Modifier.recordBackdrop(backdrop: LayerBackdrop, enabled: Boolean): Modifier =
    if (enabled) this.layerBackdrop(backdrop) else this

/** Содержимое, которое само записывается в фон стекла, не должно брать из него фон (иначе слой рисует сам себя). */
@Composable
fun WithoutBackdrop(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalBackdrop provides null) { content() }
}

@Composable
fun isDarkUi(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

// ------------------------------------------------------------------------------------------------------------
// Параметры материала

/**
 * Рецепт 'жидкого стекла' - тот же, что у стеклянных слоёв и компонентов Apple в самом редакторе
 * (data/AppleComponents.kt: glass / glassPanel, render/LiquidGlass.kt): размытие фона, линза с бликом по кромке,
 * полупрозрачная заливка, тонкая светлая обводка, мягкая тень. Так интерфейс выглядит как настоящие стеклянные слои.
 * [strength] - 'liquid' слоя (0.8 у кнопок и полей, 0.6 у панелей), [blur] - размытие фона.
 */
@Immutable
class GlassStyle(
    val blur: Dp,
    val lensHeight: Dp,
    val lensAmount: Dp,
    val fillLight: Color,
    val fillDark: Color,
    val solidLight: Color,
    val solidDark: Color,
) {
    companion object {
        /** Кнопки, поля, капсулы: как LiquidButton в библиотеке (blur 2, lens 12/24). */
        val Control = GlassStyle(
            blur = 2.dp, lensHeight = 12.dp, lensAmount = 24.dp,
            fillLight = Color(0x66FAFAFA), fillDark = Color(0x66121212),
            solidLight = Color(0xF2EEEEF3), solidDark = Color(0xF2404044),
        )

        /** Плавающие панели и поиск: как LiquidBottomTabs (blur 8, lens 24/24). */
        val Bar = GlassStyle(
            blur = 8.dp, lensHeight = 24.dp, lensAmount = 24.dp,
            fillLight = Color(0x66FAFAFA), fillDark = Color(0x66121212),
            solidLight = Color(0xF2EEEEF3), solidDark = Color(0xF2404044),
        )

        /** Большие панели с текстом и ползунками: размытие сильнее, заливка плотнее, чтобы всё читалось. */
        val Panel = GlassStyle(
            blur = 12.dp, lensHeight = 14.dp, lensAmount = 14.dp,
            fillLight = Color(0xA6FAFAFA), fillDark = Color(0x99121212),
            solidLight = Color(0xF5F7F7FA), solidDark = Color(0xF5262628),
        )
    }
}

/** Цвет заливки для мест, которые ещё красят Surface: у живого стекла заливку рисует сам [liquidGlass], поэтому прозрачный. */
@Composable
fun glassColor(base: Color, alpha: Float = 0.3f): Color {
    if (!UiStyle.ios) return base
    return if (LocalBackdrop.current != null) Color.Transparent else base
}

@Composable
fun glassElevation(normal: Dp): Dp = if (UiStyle.ios) 0.dp else normal

@Composable
fun glassBorder(): BorderStroke? = null

// ------------------------------------------------------------------------------------------------------------
// Само стекло: библиотека Backdrop (com.kyant.backdrop), рецепты как у её кнопок и нижних вкладок

/**
 * 'Жидкое стекло' iOS 26 на библиотеке Backdrop: насыщенность фона (vibrancy), размытие, линза (преломление по кромке),
 * блик по контуру и мягкая тень - всё из библиотеки. Нажатие ([press] 0..1) растягивает стекло, под пальцем появляется свечение.
 * Если фон взять нельзя (стекло выключено или Android 11-), ставится матовая заливка с той же обводкой.
 * Вне стиля iOS ничего не меняет.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    style: GlassStyle = GlassStyle.Control,
    tint: Color = Color.Unspecified,
    press: () -> Float = { 0f },
    touch: GlassTouch? = null,
): Modifier {
    if (!UiStyle.ios) return this
    val backdrop = LocalBackdrop.current
    val dark = isDarkUi()
    val tinted = tint != Color.Unspecified
    if (backdrop == null || Build.VERSION.SDK_INT < 31) {
        val rimPath = remember { Path() }
        return this
            .graphicsLayer {
                val sc = 1f + 0.07f * press().coerceIn(-0.4f, 1.8f)
                scaleX = sc
                scaleY = sc
            }
            .drawWithContent {
                val outline = rimPath.also { it.rewind(); it.addOutline(shape.createOutline(size, layoutDirection, this@drawWithContent)) }
                drawPath(outline, if (tinted) tint.copy(alpha = 0.92f) else if (dark) style.solidDark else style.solidLight)
                drawContent()
                drawPath(outline, if (dark) Color(0x4DFFFFFF) else Color(0x80FFFFFF), style = Stroke(1f.dp.toPx()))
            }
    }
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(style.blur.toPx())
            val m = size.minDimension
            if (m > 0f && m.isFinite()) {
                val h = min(style.lensHeight.toPx(), m * 0.45f)
                lens(h, min(style.lensAmount.toPx(), h * 2f))
            }
        },
        shadow = { Shadow(radius = 10f.dp, color = Color.Black.copy(alpha = 0.08f)) },
        layerBlock = {
            val sc = 1f + 0.07f * press().coerceIn(-0.4f, 1.8f)
            scaleX = sc
            scaleY = sc
        },
        onDrawSurface = {
            if (tinted) {
                drawRect(tint, blendMode = BlendMode.Hue)
                drawRect(tint.copy(alpha = 0.75f))
            } else {
                drawRect(if (dark) style.fillDark else style.fillLight)
            }
            val p = press().coerceIn(0f, 1f)
            if (p > 0.01f) {
                val c = if (touch != null && touch.hasPos) touch.pos else Offset(size.width / 2f, size.height / 2f)
                drawRect(Color.White.copy(0.08f * p), blendMode = BlendMode.Plus)
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.White.copy(0.18f * p), Color.Transparent),
                        center = c, radius = size.minDimension * 1.5f,
                    ),
                    blendMode = BlendMode.Plus,
                )
            }
        },
    )
}

/** Прежнее имя: теперь это тот же [liquidGlass]. */
@Composable
fun Modifier.frostedGlass(shape: Shape, radius: Dp = 3.dp): Modifier =
    liquidGlass(shape, if (radius.value > 10f) GlassStyle.Panel else if (radius.value > 4f) GlassStyle.Bar else GlassStyle.Control)

/** Кромка стекла без выборки фона: тонкий блик по контуру и верхний отсвет. Для алертов и других окон, где нет записанного холста. */
@Composable
fun Modifier.glassRim(shape: Shape): Modifier {
    // в Glasmio кромку рисует сама библиотека, свою имитацию поверх не накладываем
    if (UiStyle.glasmioOn) return this
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.red * 0.299f + scheme.surface.green * 0.587f + scheme.surface.blue * 0.114f < 0.5f
    val density = LocalDensity.current
    val rimPath = remember { Path() }
    return this.drawWithContent {
        drawContent()
        val w = size.width; val h = size.height
        val dp = density.density
        val outline = rimPath.also { it.rewind(); it.addOutline(shape.createOutline(size, layoutDirection, density)) }
        val white = Color.White
        clipPath(outline) {
            drawRect(
                Brush.verticalGradient(listOf(white.copy(alpha = if (dark) 0.06f else 0.25f), Color.Transparent), startY = 0f, endY = min(h * 0.4f, 60f * dp)),
                Offset.Zero, Size(w, h),
            )
        }
        drawPath(
            outline,
            Brush.linearGradient(
                0f to white.copy(alpha = if (dark) 0.55f else 0.9f), 0.3f to white.copy(alpha = 0.12f),
                0.65f to white.copy(alpha = 0.03f), 1f to white.copy(alpha = if (dark) 0.35f else 0.6f),
                start = Offset.Zero, end = Offset(w, h),
            ),
            style = Stroke(1.2f * dp),
        )
    }
}

/**
 * Затемнение у края экрана, как на iPhone (HIG: scroll edge effect): содержимое плавно уходит в цвет фона там, где под ним
 * лежат панели, и не упирается в них резким краем. [top] - градиент сверху вниз (true) или снизу вверх (false).
 */
@Composable
fun ScrollEdgeFade(color: Color, height: Dp, top: Boolean, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.fillMaxWidthCompat().height(height).background(
            Brush.verticalGradient(
                if (top) listOf(color.copy(alpha = 0.80f), color.copy(alpha = 0.42f), Color.Transparent)
                else listOf(Color.Transparent, color.copy(alpha = 0.42f), color.copy(alpha = 0.80f)),
            ),
        ),
    )
}

private fun Modifier.fillMaxWidthCompat(): Modifier = this.then(Modifier.fillMaxWidth())
