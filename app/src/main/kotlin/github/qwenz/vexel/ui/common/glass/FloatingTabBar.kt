package github.qwenz.vexel.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Вкладка плавающего таб-бара: значок и подпись (подпись видна только у выбранной). */
class FloatingTab(val ico: Ico, val label: String)

/**
 * Плавающий таб-бар-пилюля. Выбранная вкладка раскрывается: появляется подпись и овальная подсветка, всё на пружине с перелётом -
 * вкладка чуть 'проскакивает' и садится на место, соседние уступают ей место. Под пальцем вкладка проседает и отпружинивает.
 * При появлении на экране бар выезжает снизу той же пружиной.
 * MD3: контейнер surfaceContainerHigh с тенью, подсветка secondaryContainer. iOS: капсула жидкого стекла, подсветка и значок акцентного цвета.
 */
@Composable
fun FloatingTabBar(
    tabs: List<FloatingTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f)) }
    val ios = UiStyle.ios
    val backdrop = LocalBackdrop.current
    if (ios && backdrop != null && android.os.Build.VERSION.SDK_INT >= 31) {
        val selState = androidx.compose.runtime.rememberUpdatedState(selected)
        val selLambda = remember { { selState.value } }
        val onSelState = androidx.compose.runtime.rememberUpdatedState(onSelect)
        val onSelLambda = remember<(Int) -> Unit> { { i -> onSelState.value(i) } }
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            LiquidBottomTabs(
                selLambda, onSelLambda, backdrop, tabs.size,
                modifier.widthIn(max = 400.dp).fillMaxWidth().graphicsLayer {
                    translationY = (1f - enter.value) * 90.dp.toPx(); alpha = enter.value.coerceIn(0f, 1f)
                },
            ) {
                tabs.forEachIndexed { i, t ->
                    LiquidBottomTab({ onSelLambda(i) }) {
                        val fl by animateFloatAsState(if (selLambda() == i) 1f else 0f, tween(260), label = "liquidFill")
                        QIcon(t.ico, tint = androidx.compose.material3.LocalContentColor.current, size = 26.dp, fill = fl)
                        Text(t.label, style = MaterialTheme.typography.labelSmall, color = androidx.compose.material3.LocalContentColor.current, maxLines = 1)
                    }
                }
            }
        }
        return
    }
    GlassSurface(
        CircleShape,
        modifier
            .then(if (ios) Modifier.widthIn(max = 400.dp).fillMaxWidth() else Modifier)
            .graphicsLayer {
                translationY = (1f - enter.value) * 90.dp.toPx()
                alpha = enter.value.coerceIn(0f, 1f)
            },
        GlassStyle.Bar,
        classicColor = MaterialTheme.colorScheme.surfaceContainerHigh, classicElevation = 6.dp,
    ) {
        if (ios) IosTabs(tabs, selected, onSelect) else SlidingTabs(tabs, selected, onSelect)
    }
}

/** Вкладки с одной подсветкой на всех: она переезжает к выбранной и по пути меняет ширину вместе с ней. */
@Composable
private fun SlidingTabs(tabs: List<FloatingTab>, selected: Int, onSelect: (Int) -> Unit) {
    val color = MaterialTheme.colorScheme.secondaryContainer
    val pos by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.72f, stiffness = 380f), label = "tabPill")
    // левый край и ширина каждой вкладки внутри строки
    val slots = remember { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Float, Float>>() }
    Row(
        Modifier.padding(6.dp).drawBehind {
            val from = kotlin.math.floor(pos).toInt().coerceIn(0, (tabs.size - 2).coerceAtLeast(0))
            val a = slots[from] ?: return@drawBehind
            val b = slots[from + 1] ?: a
            val f = pos - from
            drawRoundRect(
                color, Offset(a.first + (b.first - a.first) * f, 0f), Size(a.second + (b.second - a.second) * f, size.height),
                CornerRadius(size.height / 2f),
            )
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEachIndexed { i, t ->
            TabItem(t, i == selected, Modifier.onGloballyPositioned { slots[i] = it.positionInParent().x to it.size.width.toFloat() }) { onSelect(i) }
        }
    }
}

/** Таб-бар iOS 26: компактная стеклянная капсула, значок над подписью, выбранная вкладка в 'линзе', которая переезжает пружиной и вспухает под пальцем. */
@Composable
private fun IosTabs(tabs: List<FloatingTab>, selected: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val n = tabs.size.coerceAtLeast(1)
    val pos by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.7f, stiffness = 320f), label = "iosTab")
    var held by remember { androidx.compose.runtime.mutableStateOf(false) }
    val lens by animateFloatAsState(if (held) 1.1f else 1f, spring(dampingRatio = 0.55f, stiffness = 420f), label = "iosLens")
    BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
        val itemW = maxWidth / n
        Box(
            Modifier.offset(x = itemW * pos).width(itemW).height(58.dp).padding(horizontal = 2.dp)
                .graphicsLayer { scaleX = lens; scaleY = lens }
                .clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.10f))
                .border(0.5.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.28f), CircleShape),
        )
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { i, t -> IosTabItem(t, i == selected, Modifier.weight(1f), { held = it }) { onSelect(i) } }
        }
    }
}

@Composable
private fun IosTabItem(tab: FloatingTab, selected: Boolean, modifier: Modifier, onHold: (Boolean) -> Unit, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    LaunchedEffect(pressed) { onHold(pressed) }
    val tint by animateColorAsState(if (selected) scheme.primary else scheme.onSurface.copy(alpha = 0.62f), label = "iosTabTint")
    val fl by animateFloatAsState(if (selected) 1f else 0f, tween(260), label = "iosTabFill")
    // мгновенный отклик на касание (не после отпускания): вкладка чуть приседает под пальцем
    val press by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "iosTabPress")
    Column(
        modifier.height(58.dp)
            .graphicsLayer { scaleX = press; scaleY = press }
            .clip(CircleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        QIcon(tab.ico, tint = tint, size = 26.dp, fill = fl)
        Text(
            tab.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium),
            color = tint, maxLines = 1,
        )
    }
}

@Composable
private fun TabItem(tab: FloatingTab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ios = UiStyle.ios
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // f: 0 - свернута, 1 - раскрыта; пружина с недолётом/перелётом даёт эффект 'желе'
    val f by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 380f), label = "tabSel")
    val press by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.4f, stiffness = 600f), label = "tabPress")
    val selectedTint = if (ios) scheme.primary else scheme.onSecondaryContainer
    val idleTint = if (ios) scheme.onSurface else scheme.onSurfaceVariant
    val tint by animateColorAsState(if (selected) selectedTint else idleTint, label = "tabTint")
    Row(
        modifier
            .height(48.dp)
            .graphicsLayer { scaleX = press; scaleY = press }
            .clip(CircleShape)
            .iceCaps()
            .clickable(interactionSource = source, indication = null, role = Role.Tab, onClick = onClick)
            // подпись свёрнутой вкладки не видна, а экранному диктору она нужна
            .semantics { contentDescription = tab.label }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QIcon(
            tab.ico,
            Modifier.graphicsLayer { val k = 1f + 0.12f * f.coerceIn(0f, 1.5f); scaleX = k; scaleY = k },
            tint = tint, size = 24.dp, fill = f.coerceIn(0f, 1f),
        )
        // подпись 'вытягивается' по ширине вслед за пружиной
        Text(
            tab.label,
            Modifier
                .layout { measurable, constraints ->
                    val p = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                    val pad = 8.dp.roundToPx()
                    val w = ((p.width + pad) * f).roundToInt().coerceAtLeast(0)
                    layout(w, p.height) { p.placeRelative(pad, 0) }
                }
                .clipToBounds()
                .graphicsLayer { alpha = f.coerceIn(0f, 1f) },
            style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1, softWrap = false,
        )
    }
}
