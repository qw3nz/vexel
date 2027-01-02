package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.common.adaptiveShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.GlassStyle
import github.qwenz.vexel.ui.common.GlassSurface
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.UiStyle
import github.qwenz.vexel.ui.common.iceCaps
import kotlinx.coroutines.delay

/**
 * Нижний док редактора: пять крупных кнопок с подписью (текст, фигура, картинка, рисовать, еще).
 * MD3: контейнер surfaceContainerHigh, у выбранного пункта овальный индикатор secondaryContainer, который растягивается пружиной.
 * iOS: капсула жидкого стекла, выбранный пункт подсвечен акцентом.
 */
@Composable
fun EditorDock(
    shapeOpen: Boolean,
    moreActive: Boolean,
    onText: () -> Unit,
    onShape: () -> Unit,
    onImage: () -> Unit,
    onDraw: () -> Unit,
    onMore: () -> Unit,
    onBounds: (Rect) -> Unit,
    onShapeBounds: (Rect) -> Unit,
) {
    GlassSurface(
        // iOS - стеклянная капсула, Material 3 и Vexel - 28dp.
        if (github.qwenz.vexel.ui.common.WinMode.on) RoundedCornerShape(4.dp)
        else if (UiStyle.ios) RoundedCornerShape(34.dp)
        else if (UiStyle.modern) MaterialTheme.shapes.extraLarge
        else RoundedCornerShape(28.dp),
        Modifier.fillMaxWidth().onGloballyPositioned { onBounds(it.boundsInRoot()) },
        GlassStyle.Bar,
        classicColor = MaterialTheme.colorScheme.surfaceContainer, classicElevation = if (UiStyle.modern) 3.dp else 6.dp,
    ) {
        Row(
            // Material 3: высота навигационной панели 80dp (пункт: индикатор 32 + зазор 4 + подпись 16 + отступы)
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = if (UiStyle.modern) 12.dp else 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DockItem(Ico.Text, tr("text"), false, Modifier.weight(1f), onText)
            DockItem(
                Ico.Shapes, tr("shape"), shapeOpen,
                Modifier.weight(1f).onGloballyPositioned { onShapeBounds(it.boundsInRoot()) }, onShape,
            )
            DockItem(Ico.Image, tr("image"), false, Modifier.weight(1f), onImage)
            DockItem(Ico.Edit, tr("dock_draw"), false, Modifier.weight(1f), onDraw)
            DockItem(Ico.Apps, tr("dock_more"), moreActive, Modifier.weight(1f), onMore)
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun DockItem(ico: Ico, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    if (UiStyle.glasmioOn) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            github.qwenz.vexel.ui.common.QIconButton(ico, onClick, label = label, selected = selected)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    val scheme = MaterialTheme.colorScheme
    val ios = UiStyle.ios
    val modern = UiStyle.modern
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    if (modern) {
        // Material 3 navigation bar item: индикатор-пилюля secondaryContainer 64x32, без масштаба под пальцем
        val ind by animateColorAsState(if (selected) scheme.secondaryContainer else scheme.secondaryContainer.copy(alpha = 0f), label = "dockInd")
        val tint by animateColorAsState(if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant, label = "dockTint")
        Column(
            // пункт навигационной панели: индикатор 64x32 в капсуле, подпись secondary под ним
            modifier.clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Tab,
                    onClick = onClick, onLongClick = onLongClick,
                )
                .padding(vertical = 4.dp)
                .semantics {
                    this.selected = selected
                    contentDescription = label
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.width(64.dp).height(32.dp).clip(CircleShape).background(ind), contentAlignment = Alignment.Center) {
                QIcon(ico, tint = tint, size = 24.dp)
            }
            Text(
                label, style = MaterialTheme.typography.labelMedium,
                color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else null,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
        }
        return
    }
    // под пальцем пункт проседает и пружинит обратно; индикатор выбранного растягивается с перелётом
    val press by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.45f, stiffness = 520f), label = "dockPress")
    val sel by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 420f), label = "dockSel")
    val indicator = if (ios) scheme.onSurface.copy(alpha = 0.14f) else scheme.secondaryContainer
    val selectedTint = if (ios) scheme.primary else scheme.onSecondaryContainer
    val idleTint = if (ios) scheme.onSurface else scheme.onSurfaceVariant
    val tint by animateColorAsState(if (selected) selectedTint else idleTint, label = "dockTint")
    Column(
        modifier
            .clip(adaptiveShape(20.dp))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .graphicsLayer { scaleX = press; scaleY = press }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.width((26f + 30f * sel.coerceIn(0f, 1.4f)).dp).height(32.dp)
                .clip(github.qwenz.vexel.ui.common.TikTok.shape(label, CircleShape))
                .background(indicator.copy(alpha = indicator.alpha * sel.coerceIn(0f, 1f)))
                .iceCaps(),
            contentAlignment = Alignment.Center,
        ) { QIcon(ico, tint = tint, size = 24.dp) }
        Text(
            label, style = MaterialTheme.typography.labelMedium, color = tint,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

/** Пункт всплывающего меню 'Еще'. [active] - включенный переключатель. */
class MoreAction(val ico: Ico, val label: String, val active: Boolean = false, val onClick: () -> Unit)

/**
 * Вертикальный стек пилюль над кнопкой 'Еще'. Пункты выпрыгивают по очереди снизу вверх (пружина с перелетом),
 * при закрытии сворачиваются обратно. Рисуется поверх холста, кладите справа над доком.
 */
@Composable
fun MoreStack(visible: Boolean, items: List<MoreAction>, modifier: Modifier = Modifier) {
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) mounted = true
        else {
            delay(items.size * 40L + 600L)
            mounted = false
        }
    }
    if (!mounted && !visible) return
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEachIndexed { i, a -> MoreItem(a, i, items.size, visible) }
    }
}

@Composable
private fun MoreItem(a: MoreAction, index: Int, count: Int, visible: Boolean) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        delay(if (visible) (count - 1 - index) * 32L else index * 18L)
        shown = visible
    }
    val s by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.58f, stiffness = 420f), label = "more")
    Box(
        Modifier.graphicsLayer {
            val k = 0.5f + 0.5f * s
            scaleX = k
            scaleY = k
            alpha = s.coerceIn(0f, 1f)
            translationY = (1f - s) * 36.dp.toPx()
            transformOrigin = TransformOrigin(1f, 1f)
        },
    ) { MorePill(a, visible) }
}

@Composable
private fun MorePill(a: MoreAction, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val glassTinted = UiStyle.ios && a.active
    GlassSurface(
        if (github.qwenz.vexel.ui.common.WinMode.on) RoundedCornerShape(4.dp) else CircleShape, Modifier,
        GlassStyle.Control,
        tint = if (glassTinted) scheme.primary else Color.Unspecified,
        classicColor = if (a.active) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        classicElevation = 3.dp,
        onClick = { if (enabled) a.onClick() },
        contentColor = if (glassTinted) Color.White else Color.Unspecified,
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Material 3: значок в тональной кнопке - onSecondaryContainer/onSurfaceVariant, а не акцент
            QIcon(
                a.ico, size = 24.dp,
                tint = when {
                    glassTinted -> Color.White
                    UiStyle.modern -> if (a.active) scheme.onSecondaryContainer else scheme.onSurfaceVariant
                    else -> scheme.primary
                },
            )
            Text(a.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
