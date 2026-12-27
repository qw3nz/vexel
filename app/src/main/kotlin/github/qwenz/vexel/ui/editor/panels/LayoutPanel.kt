package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.LayMar
import github.qwenz.vexel.data.LaySpec
import github.qwenz.vexel.data.Layouts
import github.qwenz.vexel.data.levels
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.NumberField
import github.qwenz.vexel.ui.common.PanelSection
import github.qwenz.vexel.ui.common.Text

/**
 * Раскладка выделенной группы и отступы выделенного элемента, как в XML Android Studio:
 * Linear (вертикально или горизонтально) и Frame, padding, gap, выравнивание, размер контейнера,
 * у элемента - margin, weight и положение в Frame (gravity).
 */
@Composable
fun LayoutSection(state: EditorState, initiallyOpen: Boolean = false) {
    val sel = state.selectedNodes()
    if (sel.isEmpty()) return
    IconPicker(state)
    val gid = Layouts.commonGroup(sel)
    PanelSection(trOr("lay_title", "Раскладка"), initiallyOpen = initiallyOpen) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (gid == null) {
                Text(
                    trOr("lay_need_group", "Раскладка работает у группы слоёв. Выделите два слоя или больше и соберите их в группу."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (sel.size >= 2) Button(onClick = { state.group() }, modifier = Modifier.fillMaxWidth()) { Text(trOr("lay_make_group", "Собрать в группу")) }
            } else {
                GroupLayout(state, gid)
                ElementMargins(state, gid)
            }
        }
    }
}

@Composable
private fun GroupLayout(state: EditorState, gid: String) {
    val spec = state.nodes.firstNotNullOfOrNull { n -> if (gid in n.levels) Layouts.spec(n, gid) else null }
    fun put(s: LaySpec?) = state.edit("lay") { Layouts.relayoutAll(Layouts.setSpec(it, gid, s)) }
    Text(trOr("lay_type", "Тип раскладки"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = spec == null, onClick = { put(null) }, label = { Text(trOr("lay_none", "Нет")) })
        FilterChip(selected = spec?.dir == 'v', onClick = { put((spec ?: LaySpec()).copy(dir = 'v')) }, label = { Text(trOr("lay_column", "Столбец")) })
        FilterChip(selected = spec?.dir == 'h', onClick = { put((spec ?: LaySpec()).copy(dir = 'h')) }, label = { Text(trOr("lay_row", "Строка")) })
        FilterChip(selected = spec?.dir == 'f', onClick = { put((spec ?: LaySpec()).copy(dir = 'f')) }, label = { Text("Frame") })
        FilterChip(selected = spec?.dir == 'r', onClick = { put((spec ?: LaySpec()).copy(dir = 'r')) }, label = { Text("Relative") })
    }
    if (spec == null) return
    if (spec.dir != 'f') NumberField(trOr("lay_gap", "Промежуток (gap)"), spec.gap, { put(spec.copy(gap = it.coerceAtLeast(0f))) }, Modifier.fillMaxWidth())
    Text("padding", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("L", spec.pl, { put(spec.copy(pl = it.coerceAtLeast(0f))) }, Modifier.weight(1f))
        NumberField("T", spec.pt, { put(spec.copy(pt = it.coerceAtLeast(0f))) }, Modifier.weight(1f))
        NumberField("R", spec.pr, { put(spec.copy(pr = it.coerceAtLeast(0f))) }, Modifier.weight(1f))
        NumberField("B", spec.pb, { put(spec.copy(pb = it.coerceAtLeast(0f))) }, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField(trOr("lay_w", "Ширина (0 - по содержимому)"), spec.w, { put(spec.copy(w = it.coerceAtLeast(0f))) }, Modifier.weight(1f))
        NumberField(trOr("lay_h", "Высота (0 - по содержимому)"), spec.h, { put(spec.copy(h = it.coerceAtLeast(0f))) }, Modifier.weight(1f))
    }
    if (spec.dir == 'v' || spec.dir == 'h') {
        Text(trOr("lay_align", "Выравнивание поперёк"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(trOr("lay_start", "Начало"), trOr("lay_center", "Центр"), trOr("lay_end", "Конец"), trOr("lay_stretch", "Растянуть")).forEachIndexed { i, s ->
                FilterChip(selected = spec.align == i, onClick = { put(spec.copy(align = i)) }, label = { Text(s) })
            }
        }
        Text(trOr("lay_just", "Распределение вдоль (нужен размер)"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(trOr("lay_start", "Начало"), trOr("lay_center", "Центр"), trOr("lay_end", "Конец"), "space-between").forEachIndexed { i, s ->
                FilterChip(selected = spec.just == i, onClick = { put(spec.copy(just = i)) }, label = { Text(s) })
            }
        }
    }
    Button(onClick = { put(spec) }, modifier = Modifier.fillMaxWidth()) { Text(trOr("lay_apply", "Обновить раскладку")) }
    if (spec.dir == 'v' || spec.dir == 'h') Button(
        onClick = {
            // копия выделенного элемента, а без выделения внутри группы - последнего
            val keys = state.nodes.filter { gid in it.levels }.mapNotNull { Layouts.unitKey(it, gid) }.distinct()
            val selKeys = state.selectedNodes().mapNotNull { Layouts.unitKey(it, gid) }.distinct()
            val key = selKeys.singleOrNull() ?: keys.lastOrNull()
            if (key != null) state.edit("lay") { Layouts.relayoutAll(Layouts.duplicateUnit(it, gid, key)) }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(trOr("lay_add_item", "Добавить пункт (копия выбранного)")) }
    Text(
        trOr("lay_drag_hint", "После перетаскивания слоёв нажмите «Обновить раскладку», чтобы они встали на места. Порядок в Linear задаётся положением слоёв."),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Margin, weight и gravity выделенного элемента (слой или вложенная группа) в раскладке его группы. */
@Composable
private fun ElementMargins(state: EditorState, gid: String) {
    val sel = state.selectedNodes()
    // элемент: один слой своей группы, либо выделенная группа внутри группы с раскладкой
    var parent = gid
    var uid: String? = null
    val keys = sel.mapNotNull { Layouts.unitKey(it, gid) }.distinct()
    if (keys.size == 1 && sel.size == 1) uid = keys[0]
    if (uid == null) {
        val lv = sel[0].levels
        val at = lv.indexOf(gid)
        if (at > 0) { parent = lv[at - 1]; uid = gid }
    }
    val u = uid ?: return
    val owner = state.nodes.firstOrNull { parent in it.levels && Layouts.spec(it, parent) != null } ?: return
    val ps = Layouts.spec(owner, parent) ?: return
    val first = state.nodes.firstOrNull { it.id == u || u in it.levels } ?: return
    val m = Layouts.mar(first, u)
    fun put(n: LayMar) = state.edit("mar") { Layouts.relayoutAll(Layouts.setMar(it, u, n)) }
    Text("margin", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("L", m.l, { put(m.copy(l = it)) }, Modifier.weight(1f))
        NumberField("T", m.t, { put(m.copy(t = it)) }, Modifier.weight(1f))
        NumberField("R", m.r, { put(m.copy(r = it)) }, Modifier.weight(1f))
        NumberField("B", m.b, { put(m.copy(b = it)) }, Modifier.weight(1f))
    }
    if (ps.dir == 'r') RelativeRules(state, parent, u, m, ::put)
    else if (ps.dir != 'f') NumberField(trOr("lay_weight", "Вес (weight)"), m.weight, { put(m.copy(weight = it.coerceAtLeast(0f))) }, Modifier.fillMaxWidth())
    else {
        Text("gravity", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (row in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (col in 0 until 3) FilterChip(selected = m.gravity == row * 3 + col, onClick = { put(m.copy(gravity = row * 3 + col)) }, label = { GravityMark(col, row) })
        }
    }
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(trOr("lay_free", "Фон: растянуть на весь контейнер"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        github.qwenz.vexel.ui.common.VexelSwitch(m.free, { put(m.copy(free = it)) })
    }
}

/** Значок положения в контейнере: рамка и точка в одном из девяти мест. */
@Composable
private fun GravityMark(col: Int, row: Int) {
    val color = androidx.compose.material3.LocalContentColor.current
    androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
        val u = size.width / 18f
        drawRoundRect(color.copy(alpha = 0.45f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * u))
        drawCircle(color, 2.5f * u, androidx.compose.ui.geometry.Offset((4.5f + 4.5f * col) * u, (4.5f + 4.5f * row) * u))
    }
}

/** Привязки элемента в Relative: по горизонтали и вертикали, к родителю или к соседу. */
@Composable
private fun RelativeRules(state: EditorState, parent: String, uid: String, m: LayMar, put: (LayMar) -> Unit) {
    // соседи: элементы той же раскладки, кроме самого элемента (имя берём у первого слоя)
    val sibs = LinkedHashMap<String, String>()
    for (n in state.nodes) {
        val k = Layouts.unitKey(n, parent) ?: continue
        if (k != uid && k !in sibs) sibs[k] = n.name.ifBlank { trOr("layer", "Слой") }
    }
    @Composable
    fun axis(title: String, rule: String, kinds: List<Pair<String, String>>, set: (String) -> Unit) {
        val kind = rule.substringBefore(':').ifEmpty { "pS" }
        val ref = rule.substringAfter(':', "")
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((code, label) in kinds) FilterChip(
                selected = kind == code,
                onClick = { set(if (code.startsWith("p")) code else code + ":" + (sibs.keys.firstOrNull { it == ref } ?: sibs.keys.firstOrNull().orEmpty())) },
                label = { Text(label) },
            )
        }
        if (!kind.startsWith("p") && sibs.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((k, name) in sibs) FilterChip(selected = ref == k, onClick = { set("$kind:$k") }, label = { Text(name) })
        }
    }
    axis(
        trOr("lay_rel_h", "По горизонтали"), m.rh,
        listOf("pS" to trOr("lay_p_start", "Слева"), "pC" to trOr("lay_center", "Центр"), "pE" to trOr("lay_p_end", "Справа"),
            "R" to trOr("lay_right_of", "Правее"), "L" to trOr("lay_left_of", "Левее"), "aL" to trOr("lay_al", "Левый край как у"),
            "aR" to trOr("lay_ar", "Правый край как у"), "cH" to trOr("lay_ch", "По центру соседа")),
    ) { put(m.copy(rh = it)) }
    axis(
        trOr("lay_rel_v", "По вертикали"), m.rv,
        listOf("pS" to trOr("lay_p_top", "Сверху"), "pC" to trOr("lay_center", "Центр"), "pE" to trOr("lay_p_bottom", "Снизу"),
            "B" to trOr("lay_below", "Ниже"), "A" to trOr("lay_above", "Выше"), "aT" to trOr("lay_at", "Верх как у"),
            "aB" to trOr("lay_ab", "Низ как у"), "cV" to trOr("lay_cv", "По центру соседа")),
    ) { put(m.copy(rv = it)) }
}

/** Значок пункта: когда выделен один контурный слой (PATH), его можно заменить на один из готовых. */
@Composable
private fun IconPicker(state: EditorState) {
    val n = state.selectedNodes().singleOrNull() ?: return
    if (n.kind != github.qwenz.vexel.data.NodeKind.PATH) return
    PanelSection(trOr("lay_icon", "Значок"), initiallyOpen = false) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((name, d) in github.qwenz.vexel.data.LayoutComponents.icons) FilterChip(
                selected = n.path == d,
                onClick = { state.updateNode(n.id, "icon") { it.copy(path = d) } },
                label = { Text(name) },
            )
        }
    }
}
