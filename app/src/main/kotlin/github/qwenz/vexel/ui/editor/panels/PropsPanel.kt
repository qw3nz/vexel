package github.qwenz.vexel.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.TextLayout
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.data.withTextSize
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.NumberField
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.theme.DsShape
import kotlin.math.roundToInt

private enum class PropSection { TEXT, FILL, STROKE, GEOMETRY, CORNER, OPACITY, EFFECTS, PHOTO, LAYOUT, COMPONENT, PLAY, MORE }

/**
 * Свойства выделенного слоя (Material 3): шапка с именем и размером, ряд кнопок разделов и под ним
 * один открытый раздел. Выбранная кнопка раскрывается в капсулу с подписью, остальные - только значки.
 * [onCollapse] не null в панели над выделением: там появляется кнопка «свернуть».
 */
@Composable
fun PropsPanel(
    state: EditorState,
    onEditText: (String) -> Unit,
    onOpenPanel: ((Panel) -> Unit)? = null,
    onCollapse: (() -> Unit)? = null,
) {
    val sel = state.selectedNodes()
    val n = sel.firstOrNull() ?: return
    val single = sel.size == 1
    val scheme = MaterialTheme.colorScheme
    // компонент или группа, чьи слои выделены: у него есть свои настройки
    val component = sel.map { it.group }.distinct().singleOrNull()
        ?.takeIf { github.qwenz.vexel.data.ComponentEdit.canEdit(state.nodes, it) }
    // выделен весь компонент - его настройки открываются первыми
    val whole = component != null && sel.size >= state.nodes.count { it.group == component && it.visible && !it.locked }
    val componentName = component?.takeIf { whole }?.let { github.qwenz.vexel.data.Components.nameOf(github.qwenz.vexel.data.ComponentEdit.defId(it)) }
    val noText = sel.none { it.kind == NodeKind.TEXT }

    val sections = buildList {
        if (whole) add(PropSection.COMPONENT)
        if (single && n.kind == NodeKind.TEXT) add(PropSection.TEXT)
        if (sel.any { it.kind != NodeKind.IMAGE }) add(PropSection.FILL)
        if (noText) add(PropSection.STROKE)
        if (single || onOpenPanel != null) add(PropSection.GEOMETRY)
        if (single && n.kind == NodeKind.IMAGE) add(PropSection.PHOTO)
        if (single && (n.kind == NodeKind.RECT || n.kind == NodeKind.SHAPE || n.kind == NodeKind.IMAGE)) add(PropSection.CORNER)
        add(PropSection.OPACITY)
        add(PropSection.EFFECTS)
        add(PropSection.LAYOUT)
        if (component != null && !whole) add(PropSection.COMPONENT)
        if (single) add(PropSection.PLAY)
        add(PropSection.MORE)
    }
    var picked by remember(component) { mutableStateOf<PropSection?>(null) }
    val current = picked?.takeIf { it in sections } ?: sections.first()

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // --- шапка
        var renaming by remember(state.selection) { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).clip(DsShape.card).background(scheme.secondaryContainer), contentAlignment = Alignment.Center) {
                QIcon(if (single) propKindIcon(n.kind) else Ico.Multi, tint = scheme.onSecondaryContainer)
            }
            Column(Modifier.weight(1f)) {
                if (single && renaming) OutlinedTextField(
                    value = n.name, onValueChange = { v -> state.updateNode(n.id, "name") { it.copy(name = v) } },
                    singleLine = true, shape = DsShape.field, modifier = Modifier.fillMaxWidth(),
                ) else {
                    Row(
                        Modifier.clickable(enabled = single, role = Role.Button) { renaming = true },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            componentName ?: if (single) n.name.ifBlank { tr("layer") } else tr("layers_selected", sel.size),
                            Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (single) QIcon(Ico.Edit, tint = scheme.onSurfaceVariant, size = 16.dp)
                    }
                    if (single) Text(
                        "${n.w.roundToInt()} × ${n.h.roundToInt()}",
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1,
                    )
                }
            }
            // связанная пара кнопок: скруглены наружные края
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                HeaderButton(Ico.Duplicate, tr("duplicate"), RoundedCornerShape(20.dp, 4.dp, 4.dp, 20.dp)) { state.duplicateSelected() }
                HeaderButton(Ico.Delete, tr("delete"), RoundedCornerShape(4.dp, 20.dp, 20.dp, 4.dp)) { state.deleteSelected() }
            }
            if (onCollapse != null) QIconButton(Ico.ChevronDown, onCollapse, label = tr("close"), size = 40.dp)
        }

        // --- разделы
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (s in sections) {
                val on = s == current
                val (ico, label) = propLook(s)
                if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
                    github.qwenz.vexel.ui.common.GlasmioTap({ picked = s }, Modifier.height(44.dp), selected = on, shape = CircleShape) {
                        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val tint = androidx.compose.material3.LocalContentColor.current
                            QIcon(ico, tint = tint, size = 20.dp)
                            if (on) Text(label, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1)
                        }
                    }
                } else Row(
                    Modifier.height(44.dp).clip(CircleShape)
                        .background(animateColorAsState(if (on) scheme.secondaryContainer else scheme.surfaceContainerHigh, tween(200), label = "tab").value)
                        .clickable(role = Role.Tab) { picked = s }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QIcon(ico, tint = if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant, size = 20.dp)
                    // подпись выезжает плавно, соседние вкладки не перескакивают
                    AnimatedVisibility(
                        visible = on,
                        enter = expandHorizontally(tween(200)) + fadeIn(tween(200)),
                        exit = shrinkHorizontally(tween(200)) + fadeOut(tween(100)),
                    ) {
                        Text(label, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge, color = scheme.onSecondaryContainer, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // --- открытый раздел
        // высота карточки постоянная: панель прижата к низу, и при разной высоте разделов вкладки уезжали бы из-под пальца
        Column(
            // своей прокрутки у карточки нет: прокручивается только вся панель
            Modifier.fillMaxWidth().heightIn(min = 248.dp).clip(RoundedCornerShape(16.dp)).background(scheme.surfaceContainer)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (current) {
                PropSection.TEXT -> {
                    ActionPill(Ico.Edit, tr("edit_text"), Modifier.fillMaxWidth()) { onEditText(n.id) }
                    TextSizeControl(state, n)
                    // растяжение букв по ширине и высоте; у текста в рамке его нет
                    if (!n.fixW && !n.fixH) {
                        LabeledSlider(trOr("text_scale_x", "Масштаб X"), n.txs, 0.2f..4f, "${(n.txs * 100).roundToInt()}%") { v ->
                            state.updateNode(n.id, "txs") { it.copy(txs = v).withTextSize() }
                        }
                        LabeledSlider(trOr("text_scale_y", "Масштаб Y"), n.tys, 0.2f..4f, "${(n.tys * 100).roundToInt()}%") { v ->
                            state.updateNode(n.id, "tys") { it.copy(tys = v).withTextSize() }
                        }
                    }
                    TextBoxControl(state, n)
                    FontPicker(state, n)
                    WeightControl(state, n)
                }
                PropSection.FILL -> { FillControl(state, sel); GradientControl(state, sel) }
                PropSection.STROKE -> StrokeControl(state, sel)
                PropSection.GEOMETRY -> if (single) PropGeometry(state, n) else ActionPill(Ico.Align, tr("align_short"), Modifier.fillMaxWidth()) { onOpenPanel?.invoke(Panel.Align) }
                PropSection.CORNER -> when (n.kind) {
                    NodeKind.RECT -> CornerControl(state, n)
                    NodeKind.SHAPE -> ShapeControl(state, n)
                    else -> ImageCornerControl(state, n)
                }
                PropSection.OPACITY -> OpacityControl(state, sel)
                PropSection.PHOTO -> ImageEditControl(state, sel)
                PropSection.EFFECTS -> {
                    ShadowControl(state, sel)
                    BlendLoopControl(state, sel)
                    if (noText) BlurControl(state, sel)
                    if (single && github.qwenz.vexel.data.Echo.canEcho(n)) ActionPill(Ico.Layers, tr("echo"), Modifier.fillMaxWidth()) { state.effect = "echo"; onCollapse?.invoke() }
                    if (sel.size == 2 && sel.none { it.kind == NodeKind.TEXT || it.kind == NodeKind.IMAGE })
                        ActionPill(Ico.Shapes, tr("blend"), Modifier.fillMaxWidth()) { state.effect = "blend"; onCollapse?.invoke() }
                }
                PropSection.LAYOUT -> LayoutSection(state, initiallyOpen = true)
                PropSection.COMPONENT -> ComponentPanel(state, component!!)
                PropSection.PLAY -> { ActionControl(state, n); AppearControl(state, n) }
                PropSection.MORE -> PropActions(state, sel, onOpenPanel)
            }
        }
    }
}

private fun propKindIcon(k: NodeKind) = when (k) {
    NodeKind.TEXT -> Ico.Text
    NodeKind.RECT -> Ico.Rect
    NodeKind.ELLIPSE -> Ico.Ellipse
    NodeKind.SHAPE -> Ico.Shapes
    NodeKind.IMAGE -> Ico.Image
    else -> Ico.Layers
}

private fun propKindName(k: NodeKind) = when (k) {
    NodeKind.TEXT -> trOr("kind_text", "Текст")
    NodeKind.RECT -> trOr("kind_rect", "Прямоугольник")
    NodeKind.ELLIPSE -> trOr("kind_ellipse", "Овал")
    NodeKind.SHAPE -> trOr("kind_shape", "Фигура")
    NodeKind.IMAGE -> trOr("kind_image", "Картинка")
    else -> trOr("kind_path", "Контур")
}

private fun propLook(s: PropSection): Pair<Ico, String> = when (s) {
    PropSection.TEXT -> Ico.Text to tr("sec_text")
    PropSection.FILL -> Ico.Fill to tr("fill")
    PropSection.STROKE -> Ico.Stroke to tr("stroke")
    PropSection.GEOMETRY -> Ico.Fit to trOr("quick_pos", "Размер")
    PropSection.CORNER -> Ico.Corner to tr("corner")
    PropSection.OPACITY -> Ico.Opacity to tr("transparency")
    PropSection.EFFECTS -> Ico.Shadow to tr("sec_effects")
    PropSection.PHOTO -> Ico.Gradient to trOr("img_edit", "Правка фото")
    PropSection.LAYOUT -> Ico.Grid to trOr("props_layout", "Раскладка")
    PropSection.COMPONENT -> Ico.Components to tr("sec_component")
    PropSection.PLAY -> Ico.Play to tr("sec_play")
    PropSection.MORE -> Ico.More to trOr("props_more", "Ещё")
}

@Composable
private fun HeaderButton(ico: Ico, label: String, shape: RoundedCornerShape, onClick: () -> Unit) {
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) { QIconButton(ico, onClick, label = label, size = 40.dp); return }
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(40.dp).clip(shape).background(scheme.surfaceContainerHighest).clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { QIcon(ico, tint = scheme.onSurfaceVariant, size = 20.dp) }
}

@Composable
private fun ActionPill(ico: Ico, label: String, modifier: Modifier = Modifier, height: Dp = 40.dp, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
        io.github.neoruaa.glasmio.ui.GlasmioButton(onClick = onClick, modifier = modifier) {
            val tint = io.github.neoruaa.glasmio.core.GlasmioTheme.colors.content
            QIcon(ico, tint = tint, size = 18.dp)
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    Row(
        modifier.height(height).clip(CircleShape).background(scheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        QIcon(ico, tint = scheme.onSurfaceVariant, size = 18.dp)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PropGeometry(state: EditorState, n: Node) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("X", n.x, { v -> state.updateNode(n.id, "x") { it.copy(x = v) } }, Modifier.weight(1f))
        NumberField("Y", n.y, { v -> state.updateNode(n.id, "y") { it.copy(y = v) } }, Modifier.weight(1f))
    }
    if (n.kind != NodeKind.TEXT) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField(tr("width"), n.w, { v -> resizeTo(state, n, v, null) }, Modifier.weight(1f))
        NumberField(tr("height"), n.h, { v -> resizeTo(state, n, null, v) }, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        NumberField(tr("rotation"), n.rotation, { v -> state.updateNode(n.id, "rot") { it.copy(rotation = v) } }, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((text, turn) in listOf<Pair<String, (Float) -> Float>>("0°" to { _ -> 0f }, "−90°" to { r -> (r + 270f) % 360f }, "+90°" to { r -> (r + 90f) % 360f }))
            ActionPill(Ico.Rotate90, text, Modifier.weight(1f)) { state.updateNode(n.id, "rot") { it.copy(rotation = turn(it.rotation)) } }
    }
    if (n.kind != NodeKind.TEXT) Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr("proportions"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        github.qwenz.vexel.ui.common.VexelSwitch(n.ratioLock, { v -> state.updateNode(n.id, "ratio") { it.copy(ratioLock = v) } })
    }
}

/** Порядок, группы, маска, булевы операции - всё, что было кнопками внизу старой панели. */
@Composable
private fun PropActions(state: EditorState, sel: List<Node>, onOpenPanel: ((Panel) -> Unit)?) {
    var boolMenu by remember { mutableStateOf(false) }
    val actions = buildList<Triple<Ico, String, () -> Unit>> {
        add(Triple(Ico.Forward, tr("up")) { state.reorder(forward = true, toEnd = false) })
        add(Triple(Ico.Backward, tr("down")) { state.reorder(forward = false, toEnd = false) })
        add(Triple(Ico.Front, trOr("act_front", "Поверх")) { state.reorder(forward = true, toEnd = true) })
        add(Triple(Ico.SendBack, trOr("act_back", "Под всеми")) { state.reorder(forward = false, toEnd = true) })
        if (state.hasGroupSelected()) add(Triple(Ico.Ungroup, tr("ungroup_short")) { state.ungroup() })
        else if (sel.size > 1) add(Triple(Ico.Group, tr("group_name")) { state.group() })
        if (state.canMaskSelection()) add(Triple(Ico.Mask, tr(if (state.selectionIsMask()) "mask_off_short" else "mask_short")) { state.toggleMask() })
        if (sel.size > 1) add(Triple(Ico.Rotate90, trOr("act_rot90", "90°")) { state.updateSelected("rot") { it.copy(rotation = (it.rotation + 90f) % 360f) } })
        add(Triple(Ico.Lock, tr("lock_short")) { state.updateSelected { it.copy(locked = true) }; state.clearSelection() })
        if (onOpenPanel != null) add(Triple(Ico.Align, tr("align_short")) { onOpenPanel(Panel.Align) })
    }
    val one = sel.singleOrNull()
    val clip = styleClip
    val context = androidx.compose.ui.platform.LocalContext.current
    var code by remember { mutableStateOf<github.qwenz.vexel.data.VectorCode.Art?>(null) }
    var saveIcon by remember { mutableStateOf<github.qwenz.vexel.data.VectorCode.Art?>(null) }
    val extra = buildList<Triple<Ico, String, () -> Unit>> {
        if (one != null) add(Triple(Ico.Style, trOr("style_copy", "Копировать стиль")) { styleClip = one; state.flashMessage(trOr("style_copied", "Стиль скопирован")) })
        if (clip != null) add(Triple(Ico.Fill, trOr("style_paste", "Вставить стиль")) { state.updateSelected { it.withStyleOf(clip) } })
        add(Triple(Ico.Duplicate, trOr("repeat_row", "Ряд ×3")) { repeatSelection(state, columns = 3, rows = 1) })
        add(Triple(Ico.Grid, trOr("repeat_grid", "Сетка 3×3")) { repeatSelection(state, columns = 3, rows = 3) })
        if (one != null && one.kind == NodeKind.TEXT) {
            if (one.fixW || one.fixH || one.txs != 1f || one.tys != 1f) add(Triple(Ico.Fit, trOr("text_hug", "Рамка по тексту")) {
                state.updateNode(one.id) { it.copy(fixW = false, fixH = false, txs = 1f, tys = 1f).withTextSize() }
            })
            if (one.rotation == 0f && TextLayout.layout(one).lines.size > 1) add(Triple(Ico.Text, trOr("text_split", "Разбить на строки")) { splitLines(state, one) })
        }
    }
    val vector = buildList<Triple<Ico, String, () -> Unit>> {
        add(Triple(Ico.Edit, tr("code_get")) {
            code = github.qwenz.vexel.data.VectorCode.fromNodes(sel)
            if (code == null) state.flashMessage(tr("code_nothing"))
        })
        add(Triple(Ico.Shapes, tr("icon_save")) {
            saveIcon = github.qwenz.vexel.data.VectorCode.fromNodes(sel)
            if (saveIcon == null) state.flashMessage(tr("code_nothing"))
        })
    }
    code?.let { art -> github.qwenz.vexel.ui.editor.icons.CodeDialog(art, one?.name ?: state.name, close = { code = null }) }
    saveIcon?.let { art -> github.qwenz.vexel.ui.editor.icons.SaveIconDialog(context, art, one?.name.orEmpty()) { saveIcon = null } }
    for (row in (actions + extra + vector).chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((ico, label, run) in row) ActionPill(ico, label, Modifier.weight(1f), onClick = run)
        if (row.size == 1) Spacer(Modifier.weight(1f))
    }
    BoolMenu(state, boolMenu, { boolMenu = it }) { toggle -> ActionPill(Ico.Bool, tr("combine_short"), Modifier.fillMaxWidth(), onClick = toggle) }
}

/** Слой, чей стиль скопировали: живёт, пока открыто приложение. */
private var styleClip by mutableStateOf<Node?>(null)

/** Оформление [s] на этом слое: цвета, обводка, скругление, тень, эффекты; у текста ещё шрифт и размер. */
private fun Node.withStyleOf(s: Node): Node {
    var r = copy(
        fill = s.fill, fillToken = s.fillToken, fill2 = s.fill2, gradKind = s.gradKind, gradAngle = s.gradAngle,
        stroke = s.stroke, strokeToken = s.strokeToken, strokeWidth = s.strokeWidth, opacity = s.opacity,
        corner = s.corner, cornerTok = s.cornerTok, cTL = s.cTL, cTR = s.cTR, cBR = s.cBR, cBL = s.cBL,
        shadowBlur = s.shadowBlur, shadowDx = s.shadowDx, shadowDy = s.shadowDy, shadowColor = s.shadowColor,
        blur = s.blur, softBlur = s.softBlur, liquid = s.liquid, lqDepth = s.lqDepth, lqPower = s.lqPower, lqHl = s.lqHl, lqHlW = s.lqHlW,
    )
    if (kind == NodeKind.TEXT && s.kind == NodeKind.TEXT) {
        r = r.copy(font = s.font, weight = s.weight, fontSize = s.fontSize, textTok = s.textTok, textAlign = s.textAlign).withTextSize()
    }
    return r
}

/** Копии выделенного сеткой [columns] × [rows] с равным шагом; всё одним шагом отмены. */
private fun repeatSelection(state: EditorState, columns: Int, rows: Int) {
    val sel = state.selectedNodes()
    val box = state.selectionBox() ?: return
    if (sel.isEmpty()) return
    val gap = 16f
    val copies = ArrayList<Node>()
    for (row in 0 until rows) for (col in 0 until columns) {
        if (row == 0 && col == 0) continue
        // у каждой копии свои группы, иначе они слиплись бы с оригиналом
        val groups = HashMap<String, String>()
        fun regroup(g: String): String = if (g.isEmpty()) "" else groups.getOrPut(g) { newId() + (if (g.contains('~')) "~" + g.substringAfter('~') else "") }
        val dx = col * (box.r - box.l + gap)
        val dy = row * (box.b - box.t + gap)
        for (n in sel) copies += n.copy(
            id = newId(), x = n.x + dx, y = n.y + dy, group = regroup(n.group),
            outer = n.outer.split('/').filter { it.isNotEmpty() }.joinToString("/") { regroup(it) },
        )
    }
    state.addNodes(copies)
}

/** Каждая строка текста становится отдельным слоем на том же месте. */
private fun splitLines(state: EditorState, n: Node) {
    val laid = TextLayout.layout(n)
    val step = laid.size * 1.25f
    val made = laid.lines.filter { it.text.isNotBlank() }.map { line ->
        n.copy(
            id = newId(), text = line.text, fontSize = laid.size, textTok = 0f, spans = "",
            x = n.x + line.dx * n.txs, y = n.y + (line.cy - step / 2f) * n.tys,
            fixW = false, fixH = false,
        ).withTextSize()
    }
    if (made.isEmpty()) return
    state.edit { list -> list.flatMap { if (it.id == n.id) made else listOf(it) } }
    state.clearSelection()
}
