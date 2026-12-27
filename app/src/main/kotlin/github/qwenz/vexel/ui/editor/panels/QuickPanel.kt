package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.theme.DsShape
import github.qwenz.vexel.ui.common.adaptiveShape
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import github.qwenz.vexel.render.drawNode
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import github.qwenz.vexel.ui.common.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.DesignPalette
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.data.withTextSize
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.ColorPickerDialog
import github.qwenz.vexel.ui.common.GlassStyle
import github.qwenz.vexel.ui.common.GlassSurface
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.UiStyle
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Свойства, правка которых раскрывается под сеткой (цвета, шрифт, градиент...). Всё, что правится числом или ползунком, на панели всегда. */
private enum class QTool { POS, ADJUST, LOCK, FILL, STROKE, CORNER, SHAPE, GRADIENT, SHADOW, BLUR, IMAGE, FONT, TEXT_BOX, WEIGHT }

private class QTile(val label: String, val ico: Ico?, val swatch: Int?, val selected: Boolean, val onClick: () -> Unit)

private const val TILE_COLUMNS = 4

private fun kindIcon(k: NodeKind) = when (k) {
    NodeKind.TEXT -> Ico.Text
    NodeKind.RECT -> Ico.Rect
    NodeKind.ELLIPSE -> Ico.Ellipse
    NodeKind.SHAPE -> Ico.Shapes
    NodeKind.IMAGE -> Ico.Image
    else -> Ico.Layers
}

private fun kindName(k: NodeKind) = when (k) {
    NodeKind.TEXT -> trOr("kind_text", "Текст")
    NodeKind.RECT -> trOr("kind_rect", "Прямоугольник")
    NodeKind.ELLIPSE -> trOr("kind_ellipse", "Овал")
    NodeKind.SHAPE -> trOr("kind_shape", "Фигура")
    NodeKind.IMAGE -> trOr("kind_image", "Картинка")
    else -> trOr("kind_path", "Контур")
}

private fun num(v: Float): String = if (v == v.roundToInt().toFloat()) v.roundToInt().toString() else "%.1f".format(v)

/**
 * Быстрая панель выделения. Всё важное видно сразу, без листания и раскрытия:
 *  1) слой: значок, имя, размер;
 *  2) ползунки: прозрачность и радиус (у текста - размер шрифта) прямо на панели;
 *  3) поля X, Y, W, H, R одной строкой;
 *  4) сетка свойств (заливка, обводка, углы, градиент, тень...) - цвета и сложные настройки раскрываются под сеткой;
 *  5) действия значками сеткой.
 * Большая панель 'Все свойства' остаётся как была.
 */
@Composable
fun QuickPanel(
    state: EditorState,
    onEditText: (String) -> Unit,
    onOpenPanel: (Panel) -> Unit,
    onCollapse: () -> Unit,
) {
    val sel = state.selectedNodes()
    val n = sel.firstOrNull() ?: return
    val single = sel.size == 1
    val scheme = MaterialTheme.colorScheme
    var tool by remember(state.selection) { mutableStateOf<QTool?>(null) }
    var boolMenu by remember { mutableStateOf(false) }
    var cutMenu by remember { mutableStateOf(false) }
    var photoEdit by remember { mutableStateOf(false) }
    var saveComp by remember { mutableStateOf(false) }
    if (saveComp) SaveComponentDialog(state) { saveComp = false }
    var renaming by remember(state.selection) { mutableStateOf(false) }
    fun pick(t: QTool) { tool = if (tool == t) null else t }

    val isText = n.kind == NodeKind.TEXT
    val fx = n.kind == NodeKind.RECT || n.kind == NodeKind.ELLIPSE || n.kind == NodeKind.SHAPE || n.kind == NodeKind.PATH
    val noTextImage = sel.none { it.kind == NodeKind.TEXT || it.kind == NodeKind.IMAGE }

    GlassSurface(
        // Material 3: панель - bottom sheet формы extra-large, поверхность surfaceContainerLow, уровень 2 (3dp)
        if (UiStyle.modern) MaterialTheme.shapes.extraLarge else DsShape.sheet,
        Modifier.fillMaxWidth(), GlassStyle.Panel,
        classicColor = scheme.surfaceContainerLow, classicElevation = if (UiStyle.modern) 3.dp else 6.dp,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // --- 1. слой: значок, имя (нажатие - переименовать), размер, свернуть
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (single && n.w > 0f && n.h > 0f) LayerPreview(n) else Box(
                    Modifier.size(44.dp).clip(DsShape.control).background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { QIcon(if (single) kindIcon(n.kind) else Ico.Multi, tint = scheme.onPrimaryContainer, size = 22.dp) }
                Column(Modifier.weight(1f)) {
                    if (single && renaming) {
                        github.qwenz.vexel.ui.common.OutlinedTextField(
                            value = n.name, onValueChange = { v -> state.updateNode(n.id, "name") { it.copy(name = v) } },
                            singleLine = true, shape = DsShape.field, modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            if (single) n.name.ifBlank { kindName(n.kind) } else tr("layers_selected", sel.size),
                            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = if (single) Modifier.clip(DsShape.xs).clickable { renaming = true } else Modifier,
                        )
                        if (single) Text(
                            num(n.w) + " × " + num(n.h),
                            style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1,
                        )
                    }
                }
                if (renaming) IconTap(Ico.Check, scheme.primary) { renaming = false }
                IconTap(Ico.Close, scheme.onSurfaceVariant) { onCollapse() }
            }

            // --- 2. ползунки прямо на панели: прозрачность и ещё один главный параметр слоя
            val sliders = ArrayList<@Composable () -> Unit>()
            sliders += {
                LabeledSlider(tr("opacity"), n.opacity, 0f..1f, "${(n.opacity * 100).roundToInt()}%") { v ->
                    state.updateSelected("op") { it.copy(opacity = v) }
                }
            }
            if (single && isText) sliders += {
                LabeledSlider(tr("custom_size"), n.fontSize.coerceIn(6f, 160f), 6f..160f, "${n.fontSize.roundToInt()}") { v ->
                    state.updateNode(n.id, "fs") { it.copy(fontSize = v.roundToInt().toFloat(), textTok = 0f).withTextSize() }
                }
            } else if (single && n.kind == NodeKind.RECT) sliders += {
                val maxC = min(n.w, n.h) / 2f
                LabeledSlider(tr("radius"), n.corner.coerceAtMost(maxC), 0f..maxC.coerceAtLeast(1f), "${min(n.corner, maxC).roundToInt()}") { v ->
                    state.updateNode(n.id, "corner") { it.copy(corner = v, cornerTok = 0f) }
                }
            } else if (noTextImage) sliders += {
                LabeledSlider(tr("stroke_width"), n.strokeWidth, 0f..16f, "${n.strokeWidth.roundToInt()}") { v ->
                    // без цвета обводка не видна: при первом движении ползунка берём чёрный
                    state.updateSelected("sw") { it.copy(strokeWidth = v, stroke = if (it.stroke == 0 && v > 0f) 0xFF000000.toInt() else it.stroke) }
                }
            } else if (sel.all { it.kind == NodeKind.IMAGE }) sliders += {
                LabeledSlider(tr("shadow"), n.shadowBlur, 0f..48f, if (n.shadowBlur < 0.5f) tr("blur_off") else "${n.shadowBlur.roundToInt()}") { v ->
                    state.updateSelected("shb") { it.copy(shadowBlur = v) }
                }
            }
            if (single && isText) sliders += {
                LabeledSlider(tr("stroke_width"), n.strokeWidth, 0f..16f, "${n.strokeWidth.roundToInt()}") { v ->
                    state.updateSelected("sw") { it.copy(strokeWidth = v, stroke = if (it.stroke == 0 && v > 0f) 0xFF000000.toInt() else it.stroke) }
                }
            }
            val adjustBody: @Composable () -> Unit = {
                for (pair in sliders.chunked(2)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        for (cell in pair) Box(Modifier.weight(1f)) { cell() }
                    }
                }
            }

            // --- 3. поля положения и размера одной строкой: X, Y, W, H, поворот
            val posBody: @Composable () -> Unit = { if (single) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniField("X", n.x, { v -> state.updateNode(n.id, "x") { it.copy(x = v) } }, Modifier.weight(1f))
                MiniField("Y", n.y, { v -> state.updateNode(n.id, "y") { it.copy(y = v) } }, Modifier.weight(1f))
                if (!isText) {
                    MiniField("W", n.w, { v -> resizeTo(state, n, v, null) }, Modifier.weight(1f))
                    MiniField("H", n.h, { v -> resizeTo(state, n, null, v) }, Modifier.weight(1f))
                }
                MiniField("R", n.rotation, { v -> state.updateNode(n.id, "rot") { it.copy(rotation = v) } }, Modifier.weight(1f))
            } }

            // --- 4. сетка свойств: у цвета виден сам цвет, остальное раскрывается под сеткой
            val tiles = ArrayList<QTile>()
            tiles += QTile(trOr("quick_pos", "Размер"), Ico.Rect, null, tool == QTool.POS) { pick(QTool.POS) }
            tiles += QTile(trOr("quick_adjust", "Параметры"), Ico.Layers, null, tool == QTool.ADJUST) { pick(QTool.ADJUST) }
            if (single && isText) {
                tiles += QTile(trOr("edit", "Текст"), Ico.Edit, null, false) { onEditText(n.id) }
                tiles += QTile(tr("font"), Ico.Font, null, tool == QTool.FONT) { pick(QTool.FONT) }
                tiles += QTile(tr("weight"), Ico.Text, null, tool == QTool.WEIGHT) { pick(QTool.WEIGHT) }
                tiles += QTile(tr("text_box"), Ico.Align, null, tool == QTool.TEXT_BOX) { pick(QTool.TEXT_BOX) }
            }
            if (sel.any { it.kind != NodeKind.IMAGE }) {
                tiles += QTile(if (isText) tr("color") else tr("fill"), null, n.fill, tool == QTool.FILL) { pick(QTool.FILL) }
            }
            if (sel.none { it.kind == NodeKind.IMAGE }) {
                tiles += QTile(tr("stroke"), null, if (n.strokeWidth > 0f) n.stroke else 0, tool == QTool.STROKE) { pick(QTool.STROKE) }
            }
            if (single) tiles += QTile(trOr("quick_lock", "Замок осей"), Ico.Lock, null, tool == QTool.LOCK || n.lockAxis != 0) { pick(QTool.LOCK) }
            if (single && n.kind == NodeKind.RECT) tiles += QTile(tr("corner"), Ico.Corner, null, tool == QTool.CORNER) { pick(QTool.CORNER) }
            if (single && n.kind == NodeKind.SHAPE) tiles += QTile(tr("shape"), Ico.Shapes, null, tool == QTool.SHAPE) { pick(QTool.SHAPE) }
            if (single && n.kind == NodeKind.IMAGE) tiles += QTile(trOr("img_edit", "Фото"), Ico.Image, null, false) { photoEdit = true }
            if (fx || isText) tiles += QTile(tr("gradient"), Ico.Gradient, null, tool == QTool.GRADIENT) { pick(QTool.GRADIENT) }
            if (fx || n.kind == NodeKind.IMAGE) tiles += QTile(tr("shadow"), Ico.Shadow, null, tool == QTool.SHADOW) { pick(QTool.SHADOW) }
            if (sel.none { it.kind == NodeKind.TEXT }) tiles += QTile(tr("blur_short"), Ico.Blur, null, tool == QTool.BLUR) { pick(QTool.BLUR) }
            if (single && !isText) tiles += QTile(tr("proportions"), Ico.Fit, null, n.ratioLock) {
                state.updateNode(n.id, "ratio") { it.copy(ratioLock = !it.ratioLock) }
            }
            tiles += QTile(trOr("all_properties_short", "Все свойства"), Ico.Style, null, false) { onOpenPanel(Panel.Style) }

            // --- действия с подписями: два ряда по пять
            val acts = ArrayList<QAct>()
            acts.add(QAct(trOr("act_dup", "Дубль"), { QIcon(Ico.Duplicate, tint = scheme.primary, size = 22.dp) }) { state.duplicateSelected() })
            acts.add(QAct(tr("copy"), { QIcon(Ico.Copy, tint = scheme.primary, size = 22.dp) }) { state.copySelection() })
            acts.add(QAct(tr("cut"), { QIcon(Ico.Cut, tint = scheme.primary, size = 22.dp) }) { state.cutSelection() })
            if (github.qwenz.vexel.data.Library.layers != null) acts.add(QAct(tr("paste"), { QIcon(Ico.Paste, tint = scheme.primary, size = 22.dp) }) { state.pasteLayers() })
            acts.add(QAct(tr("comp_save_short"), { QIcon(Ico.SaveComp, tint = scheme.primary, size = 22.dp) }) { saveComp = true })
            acts.add(QAct(trOr("act_up", "Выше"), { QIcon(Ico.Forward, tint = scheme.primary, size = 22.dp) }) { state.reorder(forward = true, toEnd = false) })
            acts.add(QAct(trOr("act_down", "Ниже"), { QIcon(Ico.Backward, tint = scheme.primary, size = 22.dp) }) { state.reorder(forward = false, toEnd = false) })
            acts.add(QAct(trOr("act_front", "Поверх"), { QIcon(Ico.Front, tint = scheme.primary, size = 22.dp) }) { state.reorder(forward = true, toEnd = true) })
            acts.add(QAct(trOr("act_back", "Под всеми"), { QIcon(Ico.Back, tint = scheme.primary, size = 22.dp) }) { state.reorder(forward = false, toEnd = true) })
            acts.add(QAct(trOr("act_rot90", "Поворот"), { QIcon(Ico.Rotate90, tint = scheme.primary, size = 22.dp) }) {
                state.updateSelected("rot") { it.copy(rotation = (it.rotation + 90f) % 360f) }
            })
            if (state.canMaskSelection()) acts.add(QAct(trOr("act_mask", "Маска"), { QIcon(Ico.Mask, tint = scheme.primary, size = 22.dp) }, state.selectionIsMask()) { state.toggleMask() })
            if (state.hasGroupSelected()) acts.add(QAct(trOr("act_ungroup", "Разгруппировать"), { QIcon(Ico.Ungroup, tint = scheme.primary, size = 22.dp) }) { state.ungroup() })
            else if (sel.size > 1) acts.add(QAct(trOr("act_group", "Группа"), { QIcon(Ico.Group, tint = scheme.primary, size = 22.dp) }) { state.group() })
            acts.add(QAct(trOr("act_bool", "Объединить"), { QIcon(Ico.Bool, tint = scheme.primary, size = 22.dp) }, menu = { cell -> BoolMenu(state, boolMenu, { boolMenu = it }) { cell() } }) { boolMenu = true })
            if (single || sel.size >= 2) {
                val ctx = LocalContext.current
                acts.add(QAct(trOr("act_cut", "Резать"), { ScissorsIcon(scheme.primary) }, menu = { cell ->
                    github.qwenz.vexel.ui.common.VexelMenu(cutMenu, { cutMenu = it }, anchor = { cell() }) {
                        val modes = listOf(trOr("cut_v", "Пополам по вертикали") to 0, trOr("cut_h", "Пополам по горизонтали") to 1, trOr("cut_d1", "Диагональ \\") to 2, trOr("cut_d2", "Диагональ /") to 3)
                        item(trOr("cut_lasso", "Обвести пальцем"), onClick = {
                            cutMenu = false
                            state.startLasso(n.id); onCollapse()
                        })
                        for ((title, m) in modes) item(title, onClick = {
                            cutMenu = false
                            if (!cutSelected(state, m)) Toast.makeText(ctx, tr("op_failed"), Toast.LENGTH_SHORT).show()
                        })
                    }
                }) {
                    if (single) cutMenu = true
                    else if (!state.applyBool(github.qwenz.vexel.render.BoolOp.DIVIDE)) Toast.makeText(ctx, tr("op_failed"), Toast.LENGTH_SHORT).show()
                })
            }
            if (sel.size == 1 && github.qwenz.vexel.data.Echo.canEcho(sel[0])) acts.add(QAct(trOr("quick_echo", "Эхо"), { QIcon(Ico.Layers, tint = scheme.primary, size = 22.dp) }) { state.effect = "echo"; onCollapse() })
            if (sel.size == 2 && sel.none { it.kind == NodeKind.TEXT || it.kind == NodeKind.IMAGE }) acts.add(QAct(trOr("quick_blend", "Смесь"), { QIcon(Ico.Shapes, tint = scheme.primary, size = 22.dp) }) { state.effect = "blend"; onCollapse() })
            acts.add(QAct(trOr("act_align", "Выровнять"), { QIcon(Ico.Align, tint = scheme.primary, size = 22.dp) }) { onOpenPanel(Panel.Align) })
            acts.add(QAct(trOr("act_lock", "Замок"), { QIcon(Ico.Lock, tint = scheme.primary, size = 22.dp) }) { state.updateSelected { it.copy(locked = true) }; state.clearSelection(); onCollapse() })
            acts.add(QAct(trOr("act_delete", "Удалить"), { QIcon(Ico.Delete, tint = scheme.error, size = 22.dp) }, danger = true) { state.deleteSelected() })
            // одна прокручиваемая полоса: свойства слева, действия справа; редактор выбранного раскрывается под ней
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                for (t in tiles) ChipCell(t)
                Box(Modifier.size(width = 1.dp, height = 28.dp).background(scheme.outlineVariant))
                for (a in acts) ActionCell(a)
            }
            // --- правка выбранного свойства: только для того, что не сводится к числу или ползунку
            AnimatedVisibility(visible = tool != null) {
                Surface(shape = DsShape.card, color = scheme.surfaceContainerHighest) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 170.dp).verticalScroll(rememberScrollState()).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (tool) {
                            QTool.FILL -> ColorGrid(
                                if (isText) tr("text_color") else tr("fill"), n.fill, n.fillToken, state.tone,
                                onEyedropper = { state.eyedrop = { c -> state.updateSelected("fill") { it.copy(fill = c, fillToken = -1) } } },
                            ) { c, t -> state.updateSelected("fill") { it.copy(fill = c, fillToken = t) } }
                            QTool.STROKE -> {
                                ColorGrid(
                                    tr("stroke"), n.stroke, n.strokeToken, state.tone,
                                    onEyedropper = { state.eyedrop = { c -> state.updateSelected("stroke") { it.copy(stroke = c, strokeToken = -1, strokeWidth = if (it.strokeWidth == 0f) 2f else it.strokeWidth) } } },
                                ) { c, t ->
                                    state.updateSelected("stroke") {
                                        it.copy(stroke = c, strokeToken = t, strokeWidth = if (it.strokeWidth == 0f && c != 0) 2f else it.strokeWidth)
                                    }
                                }
                            }
                            QTool.POS -> posBody()
                            QTool.ADJUST -> adjustBody()
                            QTool.LOCK -> LockAxisControl(state, n)
                            QTool.CORNER -> CornerControl(state, n)
                            QTool.SHAPE -> ShapeControl(state, n)
                            QTool.GRADIENT -> GradientControl(state, sel)
                            QTool.SHADOW -> ShadowControl(state, sel)
                            QTool.BLUR -> BlurControl(state, sel)
                            QTool.IMAGE -> ImageEditControl(state, sel)
                            QTool.FONT -> FontPicker(state, n)
                            QTool.TEXT_BOX -> TextBoxControl(state, n)
                            QTool.WEIGHT -> WeightControl(state, n)
                            null -> {}
                        }
                    }
                }
            }

        }
    }
    if (photoEdit && single && n.kind == NodeKind.IMAGE) PhotoEditorDialog(state, n) { photoEdit = false }
}

/** Слой для ножниц: часть слоя по прямой, остальное как у слоя. */
private fun cutSelected(state: EditorState, mode: Int): Boolean {
    val n = state.nodes.firstOrNull { it.id in state.selection && it.visible } ?: return false
    if (state.selection.size != 1) return false
    val parts = runCatching { github.qwenz.vexel.render.cutNode(n, mode) }.getOrNull()
    if (parts.isNullOrEmpty()) return false
    val fixed = parts.map { it.copy(group = n.group) }
    state.edit { l -> l.flatMap { if (it.id == n.id) fixed else listOf(it) } }
    state.enteredGroup = null
    state.selection = fixed.map { it.id }.toSet()
    return true
}

private class QAct(val label: String, val icon: @Composable () -> Unit, val active: Boolean = false, val danger: Boolean = false, val menu: (@Composable (cell: @Composable () -> Unit) -> Unit)? = null, val onClick: () -> Unit)

@Composable
private fun ActionCell(a: QAct) {
    val menu = a.menu
    if (menu == null) ActionCellBody(a) else menu { ActionCellBody(a) }
}

@Composable
private fun ActionCellBody(a: QAct) {
    val scheme = MaterialTheme.colorScheme
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
        github.qwenz.vexel.ui.common.GlasmioTap(a.onClick, Modifier.widthIn(min = 56.dp).heightIn(min = 52.dp), selected = a.active) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                a.icon()
                Text(a.label, style = MaterialTheme.typography.labelSmall, color = if (a.danger) io.github.neoruaa.glasmio.core.GlasmioTheme.colors.destructive else androidx.compose.material3.LocalContentColor.current, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        return
    }
    Column(
        Modifier.widthIn(min = 56.dp).heightIn(min = 52.dp).clip(DsShape.control)
            .background(if (a.active) scheme.primaryContainer else Color.Transparent)
            .clickable(onClick = a.onClick).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box(contentAlignment = Alignment.Center) { a.icon() }
        Text(a.label, style = MaterialTheme.typography.labelSmall, color = if (a.danger) scheme.error else scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Ножницы: два кольца внизу и два лезвия крестом. */
@Composable
private fun ScissorsIcon(tint: Color) {
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 24f
        val w = 2f * u
        drawCircle(tint, 3f * u, Offset(6f * u, 18f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(width = w))
        drawCircle(tint, 3f * u, Offset(18f * u, 18f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(width = w))
        drawLine(tint, Offset(8.2f * u, 15.8f * u), Offset(17.5f * u, 3.5f * u), strokeWidth = w, cap = StrokeCap.Round)
        drawLine(tint, Offset(15.8f * u, 15.8f * u), Offset(6.5f * u, 3.5f * u), strokeWidth = w, cap = StrokeCap.Round)
    }
}

/** Миниатюра слоя в шапке панели. */
@Composable
private fun LayerPreview(n: Node) {
    Box(Modifier.size(44.dp).clip(DsShape.control).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Canvas(Modifier.size(44.dp).padding(6.dp)) {
            val k = kotlin.math.min(size.width / n.w, size.height / n.h)
            translate((size.width - n.w * k) / 2f, (size.height - n.h * k) / 2f) {
                scale(k, k, Offset.Zero) { drawNode(n.copy(x = 0f, y = 0f, rotation = 0f, visible = true, opacity = 1f)) }
            }
        }
    }
}

/** Плитка свойства: значок (или кружок цвета) и короткая подпись. Выбранная подсвечена. */
@Composable
private fun TileCell(t: QTile, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (t.selected) scheme.primaryContainer else scheme.secondaryContainer
    val fg = if (t.selected) scheme.onPrimaryContainer else scheme.onSecondaryContainer
    val swatch = t.swatch
    val ico = t.ico
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
        github.qwenz.vexel.ui.common.GlasmioTap(t.onClick, modifier.height(50.dp), selected = t.selected) {
            Column(Modifier.padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val tint = androidx.compose.material3.LocalContentColor.current
                if (swatch != null) Box(
                    Modifier.size(20.dp).clip(CircleShape).background(if (swatch == 0) Color.Transparent else Color(swatch)).border(1.dp, tint.copy(alpha = 0.4f), CircleShape),
                ) else if (ico != null) QIcon(ico, tint = tint, size = 20.dp)
                Text(t.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        return
    }
    Column(
        modifier.height(50.dp).clip(DsShape.control).background(bg)
            .clickable(onClick = t.onClick).padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        if (swatch != null) Box(
            Modifier.size(20.dp).clip(CircleShape).background(if (swatch == 0) Color.Transparent else Color(swatch))
                .border(1.dp, scheme.outline, CircleShape),
        ) else if (ico != null) QIcon(ico, tint = fg, size = 20.dp)
        Text(t.label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Компактная плитка в полосе: значок или кружок цвета и подпись в одну строку. */
@Composable
private fun ChipCell(t: QTile) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (t.selected) scheme.primaryContainer else scheme.secondaryContainer
    val fg = if (t.selected) scheme.onPrimaryContainer else scheme.onSecondaryContainer
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) {
        github.qwenz.vexel.ui.common.GlasmioTap(t.onClick, Modifier.height(36.dp), selected = t.selected, shape = CircleShape) {
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val tint = androidx.compose.material3.LocalContentColor.current
                val swatch = t.swatch
                val ico = t.ico
                if (swatch != null) Box(
                    Modifier.size(18.dp).clip(CircleShape).background(if (swatch == 0) Color.Transparent else Color(swatch)).border(1.dp, tint.copy(alpha = 0.4f), CircleShape),
                ) else if (ico != null) QIcon(ico, tint = tint, size = 18.dp)
                Text(t.label, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1)
            }
        }
        return
    }
    // визуальная плашка 36 dp, зона нажатия - 48 dp
    Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier.height(36.dp).clip(if (github.qwenz.vexel.ui.common.UiStyle.modern) DsShape.chip else CircleShape).background(bg).clickable(onClick = t.onClick).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val swatch = t.swatch
            val ico = t.ico
            if (swatch != null) Box(
                Modifier.size(18.dp).clip(CircleShape).background(if (swatch == 0) Color.Transparent else Color(swatch)).border(1.dp, scheme.outline, CircleShape),
            ) else if (ico != null) QIcon(ico, tint = fg, size = 18.dp)
            Text(t.label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun ActionIcon(ico: Ico, tint: Color, active: Boolean = false, onClick: () -> Unit) {
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) { github.qwenz.vexel.ui.common.QIconButton(ico, onClick, selected = active, size = 40.dp); return }
    // Material 3: видимая плашка 40dp, зона нажатия 48dp
    Box(Modifier.size(48.dp).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent), contentAlignment = Alignment.Center) {
            QIcon(ico, tint = tint, size = 22.dp)
        }
    }
}

@Composable
private fun IconTap(ico: Ico, tint: Color, onClick: () -> Unit) {
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn) { github.qwenz.vexel.ui.common.QIconButton(ico, onClick, size = 40.dp); return }
    // Material 3: кнопка-значок 48dp с ролью кнопки и подписью для screen reader
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick), contentAlignment = Alignment.Center) { QIcon(ico, tint = tint, size = 22.dp) }
}

/** Компактное числовое поле: подпись слева, значение справа; применяется по 'Готово' или при потере фокуса. */
@Composable
private fun MiniField(label: String, value: Float, onCommit: (Float) -> Unit, modifier: Modifier = Modifier) {
    var text by remember(value) { mutableStateOf(num(value)) }
    val focus = LocalFocusManager.current
    val scheme = MaterialTheme.colorScheme
    fun commit() {
        val v = text.replace(',', '.').toFloatOrNull()
        if (v != null && abs(v - value) > 0.001f) onCommit(v) else text = num(value)
    }
    // Material 3: поле 44dp высотой и скруглением 12 (форма контрола), цвет surfaceContainerHighest
    github.qwenz.vexel.ui.common.FieldRow(modifier.height(44.dp), DsShape.field, scheme.surfaceContainerHighest, 8.dp, 4.dp) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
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

/**
 * Палитра сеткой: цвета проекта и нейтральные в несколько рядов (а не лентой), пипетка и свой цвет.
 * Цвет из тона выдаётся с токеном (слой следует тону), остальные - с token = -1.
 */
@Composable
private fun ColorGrid(
    title: String, color: Int, token: Int, tone: Tone,
    onEyedropper: (() -> Unit)?,
    onPick: (argb: Int, token: Int) -> Unit,
) {
    var picker by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val cells = ArrayList<Pair<Int, Int>>()
    DesignPalette.baseline.forEachIndexed { i, sw -> cells += tone.color(i, sw.argb) to i }
    DesignPalette.neutral.forEach { cells += it.argb to -1 }
    val perRow = 9
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
            if (onEyedropper != null) IconTap(Ico.Pipette, scheme.primary) { onEyedropper() }
            IconTap(Ico.Fill, scheme.primary) { picker = true }
        }
        for (row in cells.chunked(perRow)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for ((argb, t) in row) {
                    val selected = if (t >= 0) token == t else (token < 0 && argb == color)
                    Box(
                        Modifier.size(28.dp).clip(CircleShape)
                            .background(if (argb == 0) Color.Transparent else Color(argb))
                            .border(if (selected) 3.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant, CircleShape)
                            .clickable { onPick(argb, t) },
                        contentAlignment = Alignment.Center,
                    ) { if (argb == 0) QIcon(Ico.Close, tint = scheme.error, size = 16.dp) }
                }
                repeat(perRow - row.size) { Spacer(Modifier.size(28.dp)) }
            }
        }
    }
    if (picker) ColorPickerDialog(color, onDismiss = { picker = false }, onConfirm = { onPick(it, -1); picker = false })
}


/** Замок размера: ширина, высота или всё сразу (тогда слой только двигается). У растянутого текста есть сброс растяжения. */
@Composable
private fun LockAxisControl(state: EditorState, n: Node) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(trOr("lock_axis_title", "Замок размера"), style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((v, name) in listOf(0 to "Нет", 1 to "Ширина", 2 to "Высота", 3 to "Размер")) {
                github.qwenz.vexel.ui.common.FilterChip(selected = n.lockAxis == v, onClick = { state.updateSelected("lax") { it.copy(lockAxis = v) } }, label = { Text(trOr("lockax_$v", name)) })
            }
        }
        if (n.kind == NodeKind.TEXT && !n.fixW && !n.fixH && (n.txs != 1f || n.tys != 1f)) {
            github.qwenz.vexel.ui.common.FilterChip(selected = false, onClick = { state.updateSelected { it.copy(txs = 1f, tys = 1f).withTextSize() } }, label = { Text(trOr("text_unstretch", "Сбросить растяжение текста")) })
        }
    }
}
