package github.qwenz.vexel.ui.common

import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

/**
 * Переключатель iOS 26: зелёная дорожка и белый бегунок-капсула. Бегунок ведётся пальцем 1:1, дорожка
 * подкрашивается по мере движения; при отпускании пружина доводит от текущего значения, а сильный флик
 * доезжает даже с середины. Под пальцем бегунок растёт и становится стеклянным (дорожка просвечивает).
 * Можно и просто перетащить, и тапнуть.
 */
@Composable
fun VexelSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (!UiStyle.ios) {
        Switch(checked, onCheckedChange, modifier, enabled = enabled)
        return
    }
    if (UiStyle.glasmioOn) {
        io.github.neoruaa.glasmio.ui.GlasmioSwitch(checked, { v -> onCheckedChange?.invoke(v) }, modifier, enabled = enabled && onCheckedChange != null)
        return
    }
    val dark = isDarkUi()
    val onC = if (dark) Color(0xFF30D158) else Color(0xFF34C759)
    val offC = if (dark) Color(0xFF39393D) else Color(0xFFE9E9EA)
    val touch = rememberGlassTouch()
    val press by glassPressState(touch, enabled && onCheckedChange != null)
    val knobW = 40.dp + 10.dp * press.coerceIn(0f, 1.3f)
    val knobH = 24.dp + 3.dp * press.coerceIn(0f, 1.3f)
    // Доля 0..1: во время жеста бегунок следует за пальцем 1:1 (отклик непрерывный, а не только в конце),
    // после отпускания пружина доводит от текущего значения. Положение считается из доли: ширина бегунка
    // меняется каждый кадр под пальцем, и цель пружины от неё дёргалась бы.
    val frac = remember { Animatable(if (checked) 1f else 0f) }
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(dragFrac) { dragFrac?.let { frac.snapTo(it) } }
    LaunchedEffect(checked, dragFrac) {
        if (dragFrac != null) return@LaunchedEffect
        val target = if (checked) 1f else 0f
        if (frac.targetValue != target) frac.animateTo(target, spring(dampingRatio = 0.62f, stiffness = 460f))
    }
    val x = androidx.compose.ui.unit.lerp(2.dp, 60.dp - knobW, frac.value)
    // дорожка — не бинарный цвет, а непрерывная подкраска вслед за бегунком
    val track = androidx.compose.ui.graphics.lerp(offC, onC, frac.value)
    // лёгкий отклик при переключении, как у системного переключателя iOS
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val toggle: ((Boolean) -> Unit)? = onCheckedChange?.let { f -> { v: Boolean -> haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove); f(v) } }
    val travelPx = with(LocalDensity.current) { 18.dp.toPx() } // полный ход бегунка в покое (58dp - 40dp)
    val tracker = remember { VelocityTracker() }
    val checkedNow by rememberUpdatedState(checked)
    val toggleNow by rememberUpdatedState(toggle)
    val gestures = if (toggle != null && enabled) Modifier
        .glassTouch(touch)
        .pointerInput(travelPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startX = down.position.x
                val startFrac = frac.value
                var isDrag = false
                tracker.resetTracking()
                try {
                    drag(down.id) { change ->
                        val dx = change.position.x - startX
                        if (!isDrag && abs(dx) > viewConfiguration.touchSlop) isDrag = true
                        if (isDrag) {
                            dragFrac = (startFrac + dx / travelPx).coerceIn(0f, 1f)
                            tracker.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                        }
                    }
                    if (!isDrag) return@awaitEachGesture // тап обрабатывает clickable ниже
                    // Скорость пальца на отпускании влияет на решение (velocity handoff): флик доезжает до края.
                    val f = dragFrac ?: frac.value
                    val v = tracker.calculateVelocity().x / travelPx
                    val target = when {
                        f > 0.55f -> true
                        f < 0.45f -> false
                        v > 0.9f -> true
                        v < -0.9f -> false
                        else -> f > 0.5f
                    }
                    if (target != checkedNow) toggleNow?.invoke(target)
                } finally {
                    dragFrac = null
                }
            }
        }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { toggleNow?.invoke(!checkedNow) }
    else Modifier
    Box(
        modifier.size(width = 64.dp, height = 28.dp).graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(RoundedCornerShape(14.dp)).background(track).then(gestures),
    ) {
        val glassy = press.coerceIn(0f, 1f)
        Box(
            Modifier.offset(x = x, y = (28.dp - knobH) / 2).size(width = knobW, height = knobH)
                .shadow(3.dp + 2.dp * glassy, RoundedCornerShape(50))
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 1f - 0.40f * glassy))
                .border(0.8.dp, Color.White.copy(alpha = 0.75f * glassy), RoundedCornerShape(50)),
        )
    }
}

/**
 * Сегменты iOS 26: серая дорожка и стеклянный бегунок выбранного пункта. Бегунок едет пружиной, его можно тянуть пальцем.
 * Лежит внутри прокручиваемого содержимого, поэтому бегунок - матовое стекло без выборки фона (иначе слой рисовал бы сам себя).
 */
@Composable
fun IosSegmented(items: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (UiStyle.glasmioOn) {
        io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl(items.mapIndexed { i, t -> i to t }, selected, onSelect, modifier.fillMaxWidth(), height = 40.dp)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkUi()
    val n = items.size.coerceAtLeast(1)
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val trackBackdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(50)),
    ) {
        // жест создаётся один раз: без актуальных значений перетаскивание сравнивало бы с давно устаревшим выбором
        val selNow by androidx.compose.runtime.rememberUpdatedState(selected)
        val onSelNow by androidx.compose.runtime.rememberUpdatedState(onSelect)
        val segW = maxWidth / n
        val thumbX by animateDpAsState(segW * selected, spring(dampingRatio = 0.72f, stiffness = 420f), label = "segx")
        val touch = rememberGlassTouch()
        val press by glassPressState(touch)
        // в слой пишется только дорожка (без подписей): ползунок - стекло библиотеки Backdrop, подписи лежат сверху и не размываются
        Box(Modifier.fillMaxSize().layerBackdrop(trackBackdrop).background(scheme.surfaceContainerHigh))
        Box(
            Modifier.offset(x = thumbX).width(segW).fillMaxHeight().padding(2.dp)
                .drawBackdrop(
                    backdrop = trackBackdrop,
                    shape = { RoundedCornerShape(50) },
                    effects = {
                        vibrancy()
                        lens(8f.dp.toPx(), 16f.dp.toPx())
                    },
                    layerBlock = { val sc = 1f + 0.08f * press.coerceIn(0f, 1.4f); scaleX = sc; scaleY = sc },
                    onDrawSurface = { drawRect(if (dark) Color(0x40FFFFFF) else Color(0x66FFFFFF)) },
                ),
        )
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, t ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text(
                        t, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                        color = if (i == selected) scheme.onSurface else scheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxSize().glassTouch(touch).pointerInput(n) {
                detectHorizontalDragGestures { change, _ ->
                    val i = (change.position.x / (size.width / n.toFloat())).toInt().coerceIn(0, n - 1)
                    // тактильный тик на смене сегмента — отклик в момент самого события
                    if (i != selNow) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelNow(i) }
                }
            },
        ) {
            items.forEachIndexed { i, _ ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (i != selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        },
                )
            }
        }
    }
}

/** Галочка выбранного пункта (синяя, как в списках iOS). */
@Composable
fun IosCheck(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme.primary
    if (UiStyle.glasmioOn) { github.qwenz.vexel.ui.common.SymbolIcon("checkmark", c, modifier, 18.dp); return }
    Canvas(modifier.size(width = 18.dp, height = 14.dp)) {
        val w = 2.4.dp.toPx()
        drawLine(c, Offset(size.width * 0.05f, size.height * 0.55f), Offset(size.width * 0.38f, size.height * 0.92f), w, StrokeCap.Round)
        drawLine(c, Offset(size.width * 0.38f, size.height * 0.92f), Offset(size.width * 0.95f, size.height * 0.08f), w, StrokeCap.Round)
    }
}

/**
 * Прокрутка как в iOS: у края список тянется с сопротивлением (резинка), после отпускания и после броска
 * пружинит обратно. Подключение: nestedScroll на контейнер, [offset] - смещение содержимого (graphicsLayer на самом списке).
 */
@Stable
class IosOverscroll(private val scope: CoroutineScope) {
    var offset by mutableFloatStateOf(0f)
        private set
    private var raw = 0f
    private var job: Job? = null

    // как в плагине 'iOS Overscroll' (стиль 'Как в iOS'): c = 0.55, возврат - пружина
    private val c = 0.55f
    private val d = 1600f

    private fun rubber(x: Float) = (1f - 1f / (x * c / d + 1f)) * d
    private fun unrubber(o: Float): Float { val v = min(abs(o), d * 0.98f); return d / c * (1f / (1f - v / d) - 1f) }

    private fun settle(velocity: Float) {
        job?.cancel()
        job = scope.launch {
            animate(offset, 0f, velocity, spring(dampingRatio = 0.86f, stiffness = 190f)) { v, _ ->
                offset = v
                raw = if (v == 0f) 0f else sign(v) * unrubber(v)
            }
            offset = 0f
            raw = 0f
        }
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || offset == 0f || available.y == 0f) return Offset.Zero
            // пока содержимое оттянуто, движение в обратную сторону сначала возвращает его
            val back = (offset > 0f && available.y < 0f) || (offset < 0f && available.y > 0f)
            if (!back) return Offset.Zero
            job?.cancel()
            val next = raw + available.y
            val flips = (raw > 0f && next < 0f) || (raw < 0f && next > 0f)
            raw = if (flips) 0f else next
            offset = if (raw == 0f) 0f else sign(raw) * rubber(abs(raw))
            return if (flips) Offset(0f, available.y - next) else Offset(0f, available.y)
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
            job?.cancel()
            raw += available.y
            offset = sign(raw) * rubber(abs(raw))
            return Offset(0f, available.y)
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (offset == 0f) return Velocity.Zero
            settle(available.y)
            return available
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            // бросок дошёл до края: небольшой отскок, как в iOS
            if (available.y != 0f) settle(available.y * 0.3f)
            return available
        }
    }
}

@Composable
fun rememberIosOverscroll(): IosOverscroll {
    val scope = rememberCoroutineScope()
    return remember(scope) { IosOverscroll(scope) }
}

/** Подключает резинку iOS к контейнеру списка; вне стиля iOS ничего не меняет. */
fun Modifier.iosScrollHost(o: IosOverscroll): Modifier = if (UiStyle.ios) nestedScroll(o.connection) else this

/** Смещение самого списка под резинкой. */
fun Modifier.iosScrollShift(o: IosOverscroll): Modifier = if (UiStyle.ios) graphicsLayer { translationY = o.offset } else this


/** Маленький бейдж 'BETA' у функций, связанных с iOS (они ещё дорабатываются). */
@Composable
fun BetaBadge(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(50), color = c.tertiaryContainer, contentColor = c.onTertiaryContainer,
        modifier = modifier,
    ) {
        androidx.compose.material3.Text(
            "BETA", Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 9.sp),
            maxLines = 1,
        )
    }
}

/** Подпись с бейджем BETA справа. */
@Composable
fun LabelWithBeta(text: String, beta: Boolean = true) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.material3.Text(text)
        if (beta) { androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp)); BetaBadge() }
    }
}
