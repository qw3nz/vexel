package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.theme.DsShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import github.qwenz.vexel.ui.common.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.levels
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.detectDragGestures
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.GlassStyle
import github.qwenz.vexel.ui.common.GlassSurface
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.UiStyle
import github.qwenz.vexel.ui.common.adaptiveShape
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// ======================================================================= плавающая панель у слоя

/**
 * Мини-панель рядом с выделенным слоем (как в Figma): над слоем, а если сверху нет места - под ним.
 * Подробные свойства открываются кнопкой «Свойства» (инспектор снизу).
 */
@Composable
fun FloatingSelectionBar(
    state: EditorState,
    topLimit: Float,
    bottomLimit: Float,
    onProps: () -> Unit,
    onEditText: (String) -> Unit,
) {
    if (UiStyle.barHidden) return
    val box = state.selectionBox() ?: return
    val sel = state.selectedNodes()
    val d = LocalDensity.current.density
    val screenW = LocalConfiguration.current.screenWidthDp * d
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("qwel", android.content.Context.MODE_PRIVATE)
    var size by remember { mutableStateOf(IntSize.Zero) }
    var boolMenu by remember { mutableStateOf(false) }
    var saveComp by remember { mutableStateOf(false) }
    if (saveComp) SaveComponentDialog(state) { saveComp = false }

    val a = state.toScreen(Offset(box.l, box.t))
    val b = state.toScreen(Offset(box.r, box.b))
    val gap = 14f * d
    val margin = 8f * d
    var x = (a.x + b.x) / 2f - size.width / 2f + UiStyle.barDx * d
    var y = a.y - size.height - gap + UiStyle.barDy * d
    if (UiStyle.barDy == 0f && y < topLimit) y = b.y + gap
    y = y.coerceIn(topLimit, max(topLimit, bottomLimit - size.height))
    x = x.coerceIn(margin, max(margin, screenW - size.width - margin))

    Box(Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.onSizeChanged { size = it }) {
        GlassSurface(
            // Material 3: плавающая панель - floating toolbar капсулой на surfaceContainer, уровень 2 (3dp)
            CircleShape, Modifier.widthIn(max = ((screenW - 2 * margin) / d).dp), GlassStyle.Bar,
            classicColor = if (UiStyle.modern) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            classicElevation = if (UiStyle.modern) 3.dp else 6.dp,
        ) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val single = sel.singleOrNull()
                // ручка: тащить - двигать плашку, позиция запоминается
                Box(
                    Modifier.size(width = 26.dp, height = 36.dp).clip(CircleShape)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDrag = { ch, drag ->
                                    ch.consume()
                                    UiStyle.barDx += drag.x / d
                                    UiStyle.barDy += drag.y / d
                                },
                                onDragEnd = { prefs.edit().putFloat("bar_dx", UiStyle.barDx).putFloat("bar_dy", UiStyle.barDy).apply() },
                                onDragCancel = { prefs.edit().putFloat("bar_dx", UiStyle.barDx).putFloat("bar_dy", UiStyle.barDy).apply() },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) { QIcon(Ico.More, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp, modifier = Modifier.rotate(90f)) }
                // крестик первым: снимает выделение, и плашка уходит
                BarButton(Ico.Close, tr("close")) { state.clearSelection() }
                if (single != null && single.kind == NodeKind.TEXT) BarButton(Ico.Edit, tr("edit")) { onEditText(single.id) }
                BarButton(Ico.Style, trOr("fig_props", "Свойства"), onProps)
                BarButton(Ico.Duplicate, tr("duplicate")) { state.duplicateSelected() }
                BarButton(Ico.Copy, tr("copy")) { state.copySelection() }
                BarButton(Ico.Forward, tr("up")) { state.reorder(forward = true, toEnd = false) }
                BarButton(Ico.Backward, tr("down")) { state.reorder(forward = false, toEnd = false) }
                if (state.hasGroupSelected()) BarButton(Ico.Ungroup, tr("ungroup_short")) { state.ungroup() }
                else if (sel.size > 1) BarButton(Ico.Group, tr("group_name")) { state.group() }
                if (state.canMaskSelection()) BarButton(Ico.Mask, tr(if (state.selectionIsMask()) "mask_off_short" else "mask_short")) { state.toggleMask() }
                if (sel.size > 1) BoolMenu(state, boolMenu, { boolMenu = it }) { toggle -> BarButton(Ico.Bool, tr("combine_short"), toggle) }
                BarButton(Ico.Lock, tr("lock_short")) { state.updateSelected { it.copy(locked = true) }; state.clearSelection() }
                BarButton(Ico.Delete, tr("delete")) { state.deleteSelected() }
                // реже нужное - за удалением, чтобы частые кнопки оставались на виду
                BarButton(Ico.Cut, tr("cut")) { state.cutSelection() }
                if (github.qwenz.vexel.data.Library.layers != null) BarButton(Ico.Paste, tr("paste")) { state.pasteLayers() }
                BarButton(Ico.SaveComp, tr("comp_save_short")) { saveComp = true }
                // компактная (только значки) и скрыть совсем (вернуть - в меню «Ещё»)
                BarButton(if (UiStyle.barMini) Ico.ChevronDown else Ico.Minus, trOr("bar_mini", "Компактная")) {
                    UiStyle.barMini = !UiStyle.barMini; prefs.edit().putBoolean("bar_mini", UiStyle.barMini).apply()
                }
                BarButton(Ico.EyeOff, trOr("bar_hide", "Скрыть панель")) {
                    UiStyle.barHidden = true; prefs.edit().putBoolean("bar_hidden", true).apply()
                }
            }
        }
    }
}

/** Кнопка плавающей панели: значок с подписью (подписи включаются в настройках) или просто значок. */
@Composable
private fun BarButton(ico: Ico, label: String, onClick: () -> Unit) {
    if (!UiStyle.figmaLabels || UiStyle.barMini) { QIconButton(ico, onClick, label = label, size = 36.dp, plain = true); return }
    val scheme = MaterialTheme.colorScheme
    if (UiStyle.glasmioOn) {
        github.qwenz.vexel.ui.common.GlasmioTap(onClick, Modifier.widthIn(min = 56.dp)) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val tint = androidx.compose.material3.LocalContentColor.current
                QIcon(ico, tint = tint, size = 22.dp)
                Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
            }
        }
        return
    }
    // Material 3: цель касания кнопки плавающей панели не меньше 48dp, значок 24dp, подпись onSurfaceVariant
    val m3 = UiStyle.modern
    Column(
        Modifier.widthIn(min = 56.dp).heightIn(min = 48.dp)
            .clip(if (m3) CircleShape else DsShape.control).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        QIcon(ico, tint = if (m3) scheme.onSurfaceVariant else scheme.onSurface, size = 24.dp)
        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
    }
}

// ======================================================================= инспектор (компактные ряды)

private fun fmtF(v: Float): String =
    if (abs(v - v.roundToInt()) < 0.005f) v.roundToInt().toString() else String.format(Locale.US, "%.1f", v)

private fun hex(argb: Int): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

/** Форма полей и рядов по стилю приложения: iOS - squircle, Material 3 - крупное скругление, Vexel - компактное. */
@Composable
private fun fieldShape(): androidx.compose.ui.graphics.Shape =
    DsShape.field

// Material 3: цели касания рядов инспектора не меньше 48dp; Vexel/iOS - компактные 40dp
private val fieldHeight get() = if (UiStyle.modern) 48.dp else 40.dp

/** Узкое числовое поле с буквой слева (X, Y, W, H, R). Значение применяется по «Готово» или при потере фокуса. */
@Composable
private fun MiniField(label: String?, value: Float, modifier: Modifier = Modifier, ico: Ico? = null, onCommit: (Float) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var text by remember(value) { mutableStateOf(fmtF(value)) }
    val focus = LocalFocusManager.current
    fun commit() {
        val v = text.replace(',', '.').toFloatOrNull()
        if (v != null && abs(v - value) > 0.001f) onCommit(v) else text = fmtF(value)
    }
    github.qwenz.vexel.ui.common.FieldRow(modifier.height(fieldHeight), fieldShape(), scheme.surfaceContainerHighest, 12.dp, 8.dp) {
        if (ico != null) QIcon(ico, tint = scheme.onSurfaceVariant, size = 18.dp)
        else if (label != null) Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1)
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit(); focus.clearFocus() }),
            modifier = Modifier.weight(1f).onFocusChanged { if (!it.isFocused) commit() },
        )
    }
}

@Composable
private fun NameField(value: String, onChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    github.qwenz.vexel.ui.common.FieldRow(Modifier.fillMaxWidth().height(fieldHeight), fieldShape(), scheme.surfaceContainerHighest, 12.dp, 8.dp) {
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = MaterialTheme.typography.titleSmall.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary), modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Раздел инспектора. Material 3 и iOS: тональная карточка (как PanelSection); Vexel: заголовок и тонкая линия. */
@Composable
private fun FigSection(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val card = UiStyle.modern || UiStyle.ios
    val cardShape = DsShape.card
    Column(
        if (card) Modifier.fillMaxWidth().clip(cardShape).background(scheme.surfaceContainerHigh).padding(horizontal = 14.dp, vertical = 12.dp)
        else Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null) Text(
            title, style = if (card) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
            // Material 3: заголовок раздела - onSurfaceVariant (accent - только для главных действий)
            color = scheme.onSurfaceVariant,
        )
        content()
        if (!card) HorizontalDivider(Modifier.padding(top = 4.dp), color = scheme.outlineVariant)
    }
}

/** Ряд свойства: образец, название и значение; нажатие раскрывает полный набор настроек. */
@Composable
private fun PropRow(swatch: Int?, title: String, value: String, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        val dot: (@Composable () -> Unit)? = if (swatch != null) {
            { Box(Modifier.size(20.dp).clip(CircleShape).background(if (swatch == 0) Color.Transparent else Color(swatch)).border(1.dp, scheme.outline, CircleShape)) }
        } else null
        if (UiStyle.glasmioOn) io.github.neoruaa.glasmio.ui.GlasmioGroupedList {
            io.github.neoruaa.glasmio.ui.GlasmioListRow(
                titleContent = { Text(title, maxLines = 1) },
                detail = value,
                leading = dot,
                onClick = { open = !open },
                trailing = { QIcon(if (open) Ico.ChevronDown else Ico.ChevronRight, tint = scheme.onSurfaceVariant, size = 18.dp) },
                showTopSeparator = false,
                showDisclosure = false,
            )
        } else Row(
            Modifier.fillMaxWidth().height(fieldHeight).clip(fieldShape()).background(scheme.surfaceContainerHighest)
                .clickable { open = !open }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (swatch != null) Box(
                Modifier.size(20.dp).clip(CircleShape)
                    .background(if (swatch == 0) Color.Transparent else Color(swatch))
                    .border(1.dp, scheme.outline, CircleShape),
            )
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1)
            QIcon(if (open) Ico.ChevronDown else Ico.ChevronRight, tint = scheme.onSurfaceVariant, size = 20.dp)
        }
        if (open) Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

/** Верх инспектора для одного слоя: имя, положение, размер, поворот, скругление, прозрачность. */
@Composable
fun FigmaGeometry(state: EditorState, n: Node) {
    val hasSize = n.kind != NodeKind.TEXT
    val hasCorner = n.kind == NodeKind.RECT || n.kind == NodeKind.IMAGE
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NameField(n.name) { v -> state.updateNode(n.id, "name") { it.copy(name = v) } }
        FigSection(trOr("fig_pos", "Позиция")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniField("X", n.x, Modifier.weight(1f)) { v -> state.updateNode(n.id, "x") { it.copy(x = v) } }
                MiniField("Y", n.y, Modifier.weight(1f)) { v -> state.updateNode(n.id, "y") { it.copy(y = v) } }
            }
            if (hasSize) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniField("W", n.w, Modifier.weight(1f)) { v -> resizeTo(state, n, v, null) }
                MiniField("H", n.h, Modifier.weight(1f)) { v -> resizeTo(state, n, null, v) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniField(trOr("fig_rot", "Угол"), n.rotation, Modifier.weight(1f)) { v -> state.updateNode(n.id, "rot") { it.copy(rotation = v) } }
                if (hasCorner) MiniField(null, n.corner, Modifier.weight(1f), Ico.Corner) { v ->
                    state.updateNode(n.id, "corner") { it.copy(corner = v.coerceAtLeast(0f), cornerTok = 0f, cTL = -1f, cTR = -1f, cBR = -1f, cBL = -1f) }
                } else Box(Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                github.qwenz.vexel.ui.common.FilterChip(selected = false, onClick = { state.updateNode(n.id, "rot") { it.copy(rotation = 0f) } }, label = { Text("0°") })
                github.qwenz.vexel.ui.common.FilterChip(selected = false, onClick = { state.updateNode(n.id, "rot") { it.copy(rotation = (it.rotation - 90f + 360f) % 360f) } }, label = { Text("−90°") })
                github.qwenz.vexel.ui.common.FilterChip(selected = false, onClick = { state.updateNode(n.id, "rot") { it.copy(rotation = (it.rotation + 90f) % 360f) } }, label = { Text("+90°") })
            }
        }
        FigSection(trOr("fig_layer", "Слой")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniField(null, (n.opacity * 100f), Modifier.weight(1f), Ico.Opacity) { v ->
                    state.updateSelected("op") { it.copy(opacity = (v / 100f).coerceIn(0f, 1f)) }
                }
                if (hasSize && UiStyle.glasmioOn) github.qwenz.vexel.ui.common.GlasmioTap(
                    { state.updateNode(n.id, "ratio") { it.copy(ratioLock = !it.ratioLock) } },
                    Modifier.weight(1f).height(fieldHeight), selected = n.ratioLock, shape = CircleShape,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val tint = androidx.compose.material3.LocalContentColor.current
                        QIcon(if (n.ratioLock) Ico.Lock else Ico.Unlock, size = 18.dp, tint = tint)
                        Text(tr("proportions"), style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
                    }
                } else if (hasSize) Row(
                    Modifier.weight(1f).height(fieldHeight).clip(fieldShape())
                        .background(if (n.ratioLock) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { state.updateNode(n.id, "ratio") { it.copy(ratioLock = !it.ratioLock) } }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QIcon(if (n.ratioLock) Ico.Lock else Ico.Unlock, size = 18.dp, tint = if (n.ratioLock) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(tr("proportions"), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                } else Box(Modifier.weight(1f))
            }
        }
    }
}

/** Внешний вид в виде рядов: заливка, обводка, эффекты (+ скругление/форма/фото). Подробности раскрываются нажатием. */
@Composable
fun FigmaLook(state: EditorState, sel: List<Node>, single: Boolean) {
    val n = sel.firstOrNull() ?: return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FigSection(trOr("fig_look", "Оформление")) {
            if (sel.any { it.kind != NodeKind.IMAGE }) {
                PropRow(n.fill, if (n.kind == NodeKind.TEXT) tr("color") else tr("fill"), if (n.fill == 0) trOr("fig_none", "Нет") else hex(n.fill)) {
                    FillControl(state, sel)
                    GradientControl(state, sel)
                }
            }
            if (sel.none { it.kind == NodeKind.TEXT || it.kind == NodeKind.IMAGE }) {
                PropRow(n.stroke, tr("stroke"), if (n.strokeWidth > 0f && n.stroke != 0) hex(n.stroke) + ", " + fmtF(n.strokeWidth) else trOr("fig_none", "Нет")) {
                    StrokeControl(state, sel)
                }
            }
            if (single && n.kind == NodeKind.RECT) PropRow(null, tr("corner"), fmtF(n.corner)) { CornerControl(state, n) }
            if (single && n.kind == NodeKind.SHAPE) PropRow(null, tr("shape"), "") { ShapeControl(state, n) }
            if (single && n.kind == NodeKind.IMAGE) {
                PropRow(null, trOr("fig_img_corner", "Скругление фото"), fmtF(n.corner)) { ImageCornerControl(state, n) }
                PropRow(null, trOr("img_edit", "Правка фото"), "") { ImageEditControl(state, sel) }
            }
            PropRow(null, tr("opacity"), "${(n.opacity * 100).roundToInt()}%") { OpacityControl(state, sel) }
        }
        FigSection(trOr("fig_effects", "Эффекты")) {
            PropRow(null, tr("shadow"), "") { ShadowControl(state, sel) }
            if (sel.none { it.kind == NodeKind.TEXT }) PropRow(null, tr("blur_short"), "") { BlurControl(state, sel) }
            if (single && github.qwenz.vexel.data.Echo.canEcho(n)) {
                PropRow(null, tr("echo"), "") {
                    github.qwenz.vexel.ui.common.FilledTonalButton(onClick = { state.effect = "echo" }, modifier = Modifier.fillMaxWidth()) { Text(tr("echo")) }
                }
            }
            if (sel.size == 2 && sel.none { it.kind == NodeKind.TEXT || it.kind == NodeKind.IMAGE }) {
                PropRow(null, tr("blend"), "") {
                    github.qwenz.vexel.ui.common.FilledTonalButton(onClick = { state.effect = "blend" }, modifier = Modifier.fillMaxWidth()) { Text(tr("blend")) }
                }
            }
        }
    }
}

// ======================================================================= слои деревом

private data class TreeRow(val node: Node?, val gid: String, val depth: Int)

/** Слои как дерево (как в Figma): группы сворачиваются, вложенные слои сдвинуты вправо. Долгое нажатие - переименовать. */
@Composable
fun FigmaLayersTree(state: EditorState) {
    val scheme = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var renameId by remember { mutableStateOf<String?>(null) }
    var collapsed by remember { mutableStateOf(setOf<String>()) }
    val q = query.trim()
    // перетаскивание слоя за долгое нажатие: порядок в списке = порядок отрисовки сверху вниз
    val rowPx = with(LocalDensity.current) { 40.dp.toPx() }
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragDy by remember { mutableStateOf(0f) }
    var dragFrom by remember { mutableStateOf(-1) }
    var dragTo by remember { mutableStateOf(-1) }

    val rows = ArrayList<TreeRow>()
    if (q.isNotEmpty()) {
        for (n in state.nodes.asReversed()) if (n.name.contains(q, ignoreCase = true)) rows.add(TreeRow(n, "", 0))
    } else {
        var prev = emptyList<String>()
        for (n in state.nodes.asReversed()) {
            val lv = n.levels
            var k = 0
            while (k < prev.size && k < lv.size && prev[k] == lv[k]) k++
            for (i in k until lv.size) if (lv.take(i).none { it in collapsed }) rows.add(TreeRow(null, lv[i], i))
            if (lv.none { it in collapsed }) rows.add(TreeRow(n, "", lv.size))
            prev = lv
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (state.nodes.isEmpty()) Text(tr("empty_layers"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        if (state.nodes.size > 5) Box(
            Modifier.fillMaxWidth().height(fieldHeight).clip(fieldShape()).background(scheme.surfaceContainerHighest).padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) Text(trOr("layers_search", "Поиск по слоям"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            BasicTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary), modifier = Modifier.fillMaxWidth(),
            )
        }
        val nodeRows = rows.filter { it.node != null }.map { it.node!! }
        for (r in rows) {
            val n = r.node
            val indent = (r.depth * 16).dp
            if (n == null) {
                // заголовок группы
                val members = state.nodes.filter { r.gid in it.levels }
                val open = r.gid !in collapsed
                val allSel = members.isNotEmpty() && members.all { it.id in state.selection }
                Row(
                    Modifier.fillMaxWidth().padding(start = indent).height(34.dp).clip(DsShape.xs)
                        .background(if (allSel) scheme.secondaryContainer else Color.Transparent)
                        .clickable { state.select(members.map { it.id }.toSet()) }
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QIcon(
                        if (open) Ico.ChevronDown else Ico.ChevronRight,
                        Modifier.clip(CircleShape).clickable { collapsed = if (open) collapsed + r.gid else collapsed - r.gid }.padding(4.dp),
                        tint = scheme.onSurfaceVariant, size = 24.dp,
                    )
                    Text(trOr("fig_group", "Группа") + " (" + members.size + ")", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
            } else {
                val selected = n.id in state.selection
                val dragging = dragId == n.id
                val dropHere = dragId != null && !dragging && dragTo >= 0 && nodeRows.getOrNull(dragTo)?.id == n.id
                Row(
                    Modifier.fillMaxWidth().padding(start = indent).height(38.dp).clip(DsShape.xs)
                        .zIndex(if (dragging) 2f else 0f)
                        .graphicsLayer {
                            if (dragging) { translationY = dragDy; shadowElevation = 16f; scaleX = 1.02f; scaleY = 1.02f }
                        }
                        .background(
                            when {
                                dragging -> scheme.surfaceContainerHigh
                                dropHere -> scheme.tertiaryContainer
                                selected -> scheme.secondaryContainer
                                else -> Color.Transparent
                            },
                        )
                        .pointerInput(n.id, nodeRows.size) {
                            detectTapGestures(
                                onDoubleTap = { renameId = n.id },
                                onTap = { if (state.multi) state.toggle(n.id) else if (n.levels.isNotEmpty()) state.selectInside(n.id) else state.select(setOf(n.id)) },
                            )
                        }
                        .pointerInput(n.id, nodeRows.size, query) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    val i = nodeRows.indexOfFirst { it.id == n.id }
                                    if (i >= 0) { dragId = n.id; dragFrom = i; dragTo = i; dragDy = 0f }
                                },
                                onDrag = { ch, d ->
                                    ch.consume()
                                    dragDy += d.y
                                    dragTo = (dragFrom + (dragDy / rowPx).roundToInt()).coerceIn(0, nodeRows.lastIndex.coerceAtLeast(0))
                                },
                                onDragEnd = {
                                    val id = dragId
                                    if (id != null && dragFrom >= 0 && dragTo >= 0 && dragTo != dragFrom) {
                                        // индекс в списке слоёв (сверху вниз) переводим в индекс порядка отрисовки (снизу вверх)
                                        val total = state.nodes.size
                                        state.moveNodeTo(id, (total - 1 - dragTo).coerceIn(0, total - 1))
                                    }
                                    dragId = null; dragFrom = -1; dragTo = -1; dragDy = 0f
                                },
                                onDragCancel = { dragId = null; dragFrom = -1; dragTo = -1; dragDy = 0f },
                            )
                        }
                        .padding(start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(28.dp)) { LayerThumb(n, 28.dp) }
                    if (renameId == n.id) {
                        val focus = LocalFocusManager.current
                        BasicTextField(
                            value = n.name, onValueChange = { v -> state.updateNode(n.id, "name") { it.copy(name = v) } }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                            cursorBrush = SolidColor(scheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { renameId = null; focus.clearFocus() }),
                            modifier = Modifier.weight(1f),
                        )
                    } else Text(
                        n.name.ifBlank { tr("layer") }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                    )
                    if (n.isMask) Text(tr("mask_label"), style = MaterialTheme.typography.labelSmall, color = scheme.primary)
                    QIconButton(if (n.visible) Ico.Eye else Ico.EyeOff, { state.toggleVisible(n.id) }, label = tr("visibility"), size = 36.dp, plain = true)
                    QIconButton(if (n.locked) Ico.Lock else Ico.Unlock, { state.toggleLock(n.id) }, label = tr("locking"), size = 36.dp, plain = true, fill = if (n.locked) 1f else -1f)
                }
            }
        }
    }
}
