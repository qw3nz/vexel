package github.qwenz.vexel.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.qwenz.vexel.i18n.tr

/** Полоса прокрутки экрана iOS: страница читает её, чтобы заголовок сворачивался вместе со скроллом. */
val LocalIosScroll = compositionLocalOf<ScrollState?> { null }

/** Сколько места сверху занимают панель и большой заголовок: страница отступает на столько, но прокручивается на весь экран. */
val LocalIosTopInset = compositionLocalOf { 0.dp }

/**
 * Край прокрутки, как в iOS 26: содержимое идёт на весь экран и плавно растворяется под верхней панелью и у нижнего края,
 * а не обрезается жёсткой линией. [top] и [bottom] - высота верхней и нижней панелей, [ramp] - длина затемнения.
 */
fun Modifier.iosEdgeFade(top: Dp, bottom: Dp, ramp: Dp = 22.dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val h = size.height
        if (h <= 0f) return@drawWithContent
        val t = top.toPx(); val b = bottom.toPx(); val r = ramp.toPx()
        val stops = arrayOf(
            0f to Color.Transparent,
            ((t - r).coerceAtLeast(0f) / h) to Color.Transparent,
            ((t + r * 0.6f).coerceAtMost(h) / h) to Color.Black,
            ((h - b - r).coerceAtLeast(0f) / h) to Color.Black,
            (h - b * 0.25f).coerceAtLeast(0f).div(h) to Color.Black.copy(alpha = 0.12f),
            1f to Color.Black.copy(alpha = 0.04f),
        )
        drawRect(Brush.verticalGradient(colorStops = stops), blendMode = BlendMode.DstIn)
    }

/**
 * Экран iOS с большим заголовком: страница прокручивается под стеклянной панелью на весь экран,
 * большой заголовок уезжает вверх и превращается в маленький по центру панели.
 */
@Composable
internal fun IosLargeTitleScreen(title: String, onBack: (() -> Unit)?, bottomExtra: Dp = 0.dp, content: @Composable () -> Unit) {
    if (onBack != null) androidx.activity.compose.BackHandler(onBack = onBack)
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barH = 56.dp
    val titleH = 60.dp
    val titleHPx = with(density) { titleH.toPx() }
    val progress by remember { derivedStateOf { (scroll.value / titleHPx).coerceIn(0f, 1f) } }
    val overscroll = rememberIosOverscroll()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        CompositionLocalProvider(LocalIosScroll provides scroll, LocalIosTopInset provides (status + barH + titleH)) {
            Box(Modifier.fillMaxSize().iosScrollHost(overscroll).iosEdgeFade(top = status + barH, bottom = navBar + 8.dp + bottomExtra)) {
                Box(Modifier.fillMaxSize().iosScrollShift(overscroll)) { content() }
            }
        }
        // большой заголовок: уезжает вместе с прокруткой и гаснет
        Box(
            Modifier.padding(top = status + barH).fillMaxWidth().height(titleH)
                .graphicsLayer { translationY = -scroll.value.toFloat(); alpha = 1f - progress },
            contentAlignment = Alignment.CenterStart,
        ) {
            github.qwenz.vexel.ui.common.Text(
                title, Modifier.padding(start = 20.dp),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
            )
        }
        // верхняя панель: кнопка назад в стекле и маленький заголовок, проявляется по мере прокрутки
        Box(Modifier.padding(top = status).fillMaxWidth().height(barH)) {
            if (onBack != null) { if (UiStyle.glasmioOn) io.github.neoruaa.glasmio.ui.GlasmioIconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)) { io.github.neoruaa.glasmio.icons.SfIcon(io.github.neoruaa.glasmio.icons.SfSymbol.ChevronBack, tr("back")) } else GlassIconButton(Ico.Back, onBack, label = tr("back"), size = 44.dp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)) }
            github.qwenz.vexel.ui.common.Text(
                title, Modifier.align(Alignment.Center).graphicsLayer { alpha = progress },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
            )
        }
    }
}
