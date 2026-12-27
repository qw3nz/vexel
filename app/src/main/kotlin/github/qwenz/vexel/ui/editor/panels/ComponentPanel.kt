package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.common.Ico
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.ComponentEdit
import github.qwenz.vexel.data.Components
import github.qwenz.vexel.data.DesignKit
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.PickItems
import github.qwenz.vexel.data.PlayMode
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.data.scaledBy
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.ColorPickerDialog
import github.qwenz.vexel.ui.common.FilledTonalButton
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.Slider
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.VexelSwitch
import github.qwenz.vexel.ui.theme.DsShape
import kotlin.math.roundToInt

/** Настройки компонента: данные, состояние, подписи, цвета, размер и части. Всё меняется прямо на холсте и отменяется. */
@Composable
fun ComponentPanel(state: EditorState, group: String) {
    val all = state.nodes
    val members = ComponentEdit.members(all, group)
    if (members.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ComponentData(state, group)
        ComponentState(state, group)
        if (PickItems.canEdit(all, group)) ComponentControls(state, group)
        ComponentTexts(state, group)
        ComponentColors(state, group)
        ComponentShape(state, group)
        ComponentParts(state, group)
        ComponentIcons(state, group)
        val def = Components.all.firstOrNull { it.id == ComponentEdit.defId(group) }
        if (def != null) FilledTonalButton({ resetComponent(state, group) }, Modifier.fillMaxWidth()) { Text(tr("ce_reset")) }
    }
}

/** Вернуть компонент к виду заготовки: на том же месте и той же ширины. */
private fun resetComponent(state: EditorState, group: String) {
    val def = Components.all.firstOrNull { it.id == ComponentEdit.defId(group) } ?: return
    val old = ComponentEdit.bounds(state.nodes, group) ?: return
    val built = state.styled(def.build(0f, 0f, newId(), state.tone))
    val box = github.qwenz.vexel.data.boundsOf(built) ?: return
    if (box.w <= 0f) return
    val k = old.w / box.w
    val fresh = built.scaledBy(k, box.cx, box.cy).map {
        it.copy(x = it.x + old.cx - box.cx, y = it.y + old.cy - box.cy, group = group)
    }
    state.editGroup("cereset" + newId(), group) { all ->
        val first = all.firstOrNull { it.group == group } ?: return@editGroup all
        val at = all.indexOf(first)
        val rest = all.filter { it.group != group }
        rest.take(at) + fresh.map { it.copy(outer = first.outer, lay = first.lay, mar = first.mar) } + rest.drop(at)
    }
}

@Composable
private fun PanelTitle(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Ряд из кнопок минус, значение, плюс. */
@Composable
private fun StepRow(title: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        QIconButton(Ico.Minus, onMinus, label = trOr("less", "Меньше"), size = 40.dp)
        Text(value, style = MaterialTheme.typography.titleSmall)
        QIconButton(Ico.Add, onPlus, label = trOr("more_value", "Больше"), size = 40.dp)
    }
}

@Composable
private fun Chips(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, l -> FilterChip(selected = i == selected, onClick = { onPick(i) }, label = { Text(l) }) }
    }
}

@Composable
private fun ComponentData(state: EditorState, group: String) {
    val data = ComponentEdit.data(state.nodes, group) ?: return
    fun put(d: ComponentEdit.Data, key: String = "cedata") =
        state.editGroup(key + group, group) { ComponentEdit.setData(it, state.tone, group, d) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelTitle(tr("ce_data"))
        when (data) {
            is ComponentEdit.Data.Donut -> {
                data.values.forEachIndexed { i, v ->
                    LabeledSlider(tr("ce_segment", i + 1), v.toFloat(), 0f..100f, "$v%") { nv ->
                        val rest = data.values.withIndex().sumOf { if (it.index == i) 0 else it.value }
                        // все доли вместе не больше круга
                        val top = (100 - rest - 2 * (data.values.size - 1)).coerceAtLeast(1)
                        put(data.copy(values = data.values.toMutableList().also { it[i] = nv.roundToInt().coerceIn(0, top) }), "ceseg$i")
                    }
                }
                StepRow(tr("ce_segments"), "${data.values.size}", {
                    if (data.values.size > 1) put(data.copy(values = data.values.dropLast(1)), "cen" + newId())
                }, {
                    if (data.values.size < 5) {
                        // место под новую долю берётся из самой большой
                        val big = data.values.indices.maxByOrNull { data.values[it] } ?: 0
                        val cut = (data.values[big] / 3).coerceAtLeast(5)
                        val next = data.values.toMutableList().also { it[big] = (it[big] - cut).coerceAtLeast(0) } + (cut - 2).coerceAtLeast(3)
                        put(data.copy(values = next), "cen" + newId())
                    }
                })
            }
            is ComponentEdit.Data.Bars -> {
                data.values.forEachIndexed { i, v ->
                    LabeledSlider(data.labels.getOrElse(i) { "${i + 1}" }.ifBlank { "${i + 1}" }, v.toFloat(), 0f..100f, "$v") { nv ->
                        put(data.copy(values = data.values.toMutableList().also { it[i] = nv.roundToInt() }), "cebar$i")
                    }
                }
                StepRow(tr("ce_bars"), "${data.values.size}", {
                    if (data.values.size > 2) put(data.copy(values = data.values.dropLast(1), labels = data.labels.dropLast(1), highlight = data.highlight.coerceAtMost(data.values.size - 2)), "cen" + newId())
                }, {
                    if (data.values.size < 12) put(data.copy(values = data.values + 50, labels = data.labels + "${data.values.size + 1}"), "cen" + newId())
                })
                PanelTitle(tr("ce_highlight"))
                Chips(data.labels.mapIndexed { i, l -> l.ifBlank { "${i + 1}" } }, data.highlight) { put(data.copy(highlight = it), "ceh" + newId()) }
            }
            is ComponentEdit.Data.Rating -> {
                LabeledSlider(tr("ce_stars_filled"), data.value.toFloat(), 0f..data.count.toFloat(), "${data.value} / ${data.count}") { put(data.copy(value = it.roundToInt()), "cerv") }
                StepRow(tr("ce_stars"), "${data.count}", {
                    if (data.count > 3) put(data.copy(count = data.count - 1, value = data.value.coerceAtMost(data.count - 1)), "cen" + newId())
                }, { if (data.count < 10) put(data.copy(count = data.count + 1), "cen" + newId()) })
            }
            is ComponentEdit.Data.Calendar -> {
                StepRow(tr("ce_month"), "${DesignKit.months[data.month]} ${data.year}", {
                    put(if (data.month == 0) data.copy(month = 11, year = data.year - 1) else data.copy(month = data.month - 1), "cen" + newId())
                }, {
                    put(if (data.month == 11) data.copy(month = 0, year = data.year + 1) else data.copy(month = data.month + 1), "cen" + newId())
                })
                val days = DesignKit.monthShape(data.year, data.month).first
                LabeledSlider(tr("ce_day"), data.day.toFloat(), 0f..days.toFloat(), if (data.day == 0) trOr("none", "Нет") else "${data.day}") { put(data.copy(day = it.roundToInt()), "ceday") }
            }
            is ComponentEdit.Data.Skeleton -> StepRow(tr("ce_lines"), "${data.lines}", {
                if (data.lines > 1) put(data.copy(lines = data.lines - 1), "cen" + newId())
            }, { if (data.lines < 8) put(data.copy(lines = data.lines + 1), "cen" + newId()) })
            is ComponentEdit.Data.Steps -> {
                StepRow(tr("ce_steps"), "${data.count}", {
                    if (data.count > 2) put(data.copy(count = data.count - 1, current = data.current.coerceAtMost(data.count - 1)), "cen" + newId())
                }, { if (data.count < 6) put(data.copy(count = data.count + 1), "cen" + newId()) })
                LabeledSlider(tr("ce_done_steps"), data.current.toFloat(), 0f..data.count.toFloat(), "${data.current}") { put(data.copy(current = it.roundToInt()), "cest") }
            }
            is ComponentEdit.Data.Keyboard -> Chips(listOf("QWERTY", "ЙЦУКЕН"), if (data.lang == "ru") 1 else 0) {
                put(data.copy(lang = if (it == 1) "ru" else "en"), "cen" + newId())
            }
        }
    }
}

/** Вкл/выкл, положение ползунка, выбранный пункт: те же состояния, что в режиме 'Играть', только сразу в проект. */
@Composable
private fun ComponentState(state: EditorState, group: String) {
    val w = ComponentEdit.widget(state.nodes, group) ?: return
    val value = PlayMode.initial(w)
    fun put(v: Float, key: String) = state.editGroup(key + group, group) { ComponentEdit.setState(it, state.tone, group, v) }
    when (w.kind) {
        "slider", "progress" -> LabeledSlider(tr("ce_value"), value * 100f, 0f..100f, "${(value * 100).roundToInt()}%") { put(it / 100f, "ceval") }
        "pick" -> {
            val n = PlayMode.pickCount(w)
            if (n > 1) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelTitle(tr("ce_selected"))
                Chips((1..n).map { "$it" }, value.roundToInt()) { put(it.toFloat(), "cepick" + newId()) }
            }
        }
        "counter" -> StepRow(tr("ce_value"), "${value.roundToInt()}", { put((value - 1f).coerceAtLeast(0f), "cen" + newId()) }, { put((value + 1f).coerceAtMost(99f), "cen" + newId()) })
        "switch", "check", "radio", "chip", "focus", "reveal" -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tr(if (w.kind == "focus") "ce_focused" else if (w.kind == "reveal") "ce_opened" else "ce_on"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            VexelSwitch(value >= 0.5f, { put(if (it) 1f else 0f, "cetog" + newId()) })
        }
    }
}

@Composable
private fun ComponentTexts(state: EditorState, group: String) {
    val texts = ComponentEdit.texts(state.nodes, group)
    if (texts.isEmpty()) return
    var full by remember(group) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelTitle(tr("ce_texts"))
        // у клавиатуры и календаря подписей десятки - сначала показываются первые
        val shown = if (full) texts else texts.take(8)
        for (t in shown) androidx.compose.runtime.key(t.id) {
            OutlinedTextField(
                value = t.text,
                onValueChange = { v -> state.editGroup("cetext" + t.id, group) { ComponentEdit.setText(it, group, t.id, v) } },
                modifier = Modifier.fillMaxWidth(), shape = DsShape.field,
            )
        }
        if (texts.size > shown.size) FilterChip(selected = false, onClick = { full = true }, label = { Text(tr("ce_more", texts.size - shown.size)) })
    }
}

@Composable
private fun ComponentColors(state: EditorState, group: String) {
    val colors = ComponentEdit.colors(state.nodes, group)
    if (colors.isEmpty()) return
    var editing by remember(group) { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelTitle(tr("ce_colors"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in colors) {
                val name = String.format(java.util.Locale.US, "#%06X", c and 0xFFFFFF)
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Color(c))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { editing = c }.semantics { contentDescription = name },
                )
            }
        }
    }
    editing?.let { from ->
        ColorPickerDialog(from, onDismiss = { editing = null }) { to ->
            state.editGroup("cecolor" + newId(), group) { ComponentEdit.recolor(it, group, from, to) }
            editing = null
        }
    }
}

@Composable
private fun ComponentShape(state: EditorState, group: String) {
    val b = ComponentEdit.bounds(state.nodes, group) ?: return
    val def = Components.all.firstOrNull { it.id == ComponentEdit.defId(group) }
    // масштаб относительно размера, в котором компонент вставляется на этот лист
    val base = def?.let { it.w * state.componentScaleFactor() }
    // сумма 'увеличить' за время жизни панели: для своих групп без заготовки
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PanelTitle(tr("ce_size", b.w.roundToInt(), b.h.roundToInt()))
        if (base != null && base > 0f) {
            val k = b.w / base
            LabeledSlider(tr("ce_scale"), k, 0.25f..4f, "×${(k * 100).roundToInt() / 100f}") { nk ->
                state.editGroup("cescale$group", group) { l -> ComponentEdit.scale(l, group, nk / k) }
            }
        } else StepRow(tr("ce_scale"), "", {
            state.editGroup("cen" + newId(), group) { ComponentEdit.scale(it, group, 1f / 1.15f) }
        }, { state.editGroup("cen" + newId(), group) { ComponentEdit.scale(it, group, 1.15f) } })
        if (!PickItems.canEdit(state.nodes, group)) {
            val top = maxOf(state.width, b.w, 100f)
            LabeledSlider(tr("width"), b.w, 24f..top, "${b.w.roundToInt()}") { nw ->
                state.editGroup("cewidth$group", group) { ComponentEdit.stretch(it, group, nw) }
            }
        }
        val round = ComponentEdit.roundness(state.nodes, group)
        if (round != null) LabeledSlider(tr("ce_rounding"), round * 100f, 0f..100f, "${(round * 100).roundToInt()}%") { v ->
            state.editGroup("ceround$group", group) { ComponentEdit.setRoundness(it, group, v / 100f) }
        }
    }
}

@Composable
private fun ComponentParts(state: EditorState, group: String) {
    val parts = ComponentEdit.parts(state.nodes, group)
    if (parts.size < 2) return
    var full by remember(group) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PanelTitle(tr("ce_parts"))
        val shown = if (full) parts else parts.take(6)
        for (p in shown) Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            val name = p.name.ifBlank { tr(if (p.kind == NodeKind.ELLIPSE) "kind_ellipse" else "kind_rect") }
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            VexelSwitch(p.visible, { v -> state.editGroup("cepart" + newId(), group) { ComponentEdit.setVisible(it, group, p, v) } })
        }
        if (parts.size > shown.size) FilterChip(selected = false, onClick = { full = true }, label = { Text(tr("ce_more", parts.size - shown.size)) })
    }
}

@Composable
private fun ComponentIcons(state: EditorState, group: String) {
    val icons = ComponentEdit.icons(state.nodes, group, tr("icon"))
    if (icons.isEmpty()) return
    var swapping by remember(group) { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelTitle(tr("ce_icons"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            icons.take(12).forEachIndexed { i, _ -> FilterChip(selected = false, onClick = { swapping = i }, label = { Text(tr("ce_icon_n", i + 1)) }) }
        }
    }
    val index = swapping ?: return
    val ids = icons.getOrNull(index) ?: return
    androidx.compose.ui.window.Dialog(onDismissRequest = { swapping = null }) {
        androidx.compose.material3.Surface(shape = DsShape.card, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("ce_icon_n", index + 1), style = MaterialTheme.typography.titleMedium)
                IconGallery(state) { style, name, fill ->
                    val res = ComponentEdit.swapIcon(state.nodes, state.tone, ids, style, name, fill)
                    if (res != null) { state.editGroup("ceicon" + newId(), group) { res }; swapping = null }
                    res != null
                }
            }
        }
    }
}
