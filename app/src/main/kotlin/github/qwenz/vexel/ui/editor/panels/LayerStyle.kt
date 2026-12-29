package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.SectionTitle
import github.qwenz.vexel.ui.common.Text
import kotlin.math.roundToInt

@Composable
private fun Choice(title: String, keys: List<String>, selected: Int, pick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle(tr(title))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            keys.forEachIndexed { i, key -> FilterChip(selected = selected == i, onClick = { pick(i) }, label = { Text(tr(key)) }) }
        }
    }
}

/** Толщина фигуры или значка и вид линий: концы, стыки, пунктир. */
@Composable
fun LineStyleControl(state: EditorState, sel: List<Node>) {
    val n = sel.firstOrNull() ?: return
    if (sel.any { it.fill ushr 24 != 0 && it.kind != NodeKind.IMAGE && it.kind != NodeKind.TEXT }) {
        // предел зависит от размера: у значка 24 пт и у плаката разные разумные значения
        val limit = (minOf(n.w, n.h) / 8f).coerceIn(2f, 40f)
        LabeledSlider(tr("thicken"), n.thicken, -limit / 2f..limit, "${(n.thicken * 10).roundToInt() / 10f}") { v ->
            val snapped = if (kotlin.math.abs(v) < limit / 40f) 0f else v
            state.updateSelected("thicken") { it.copy(thicken = snapped) }
        }
    }
    if (n.strokeWidth > 0f) {
        Choice("line_cap", listOf("cap_butt", "cap_round", "cap_square"), n.cap) { v -> state.updateSelected("cap") { it.copy(cap = v) } }
        Choice("line_join", listOf("join_miter", "join_round", "join_bevel"), n.join) { v -> state.updateSelected("join") { it.copy(join = v) } }
        LabeledSlider(tr("dash"), n.dash, 0f..40f, if (n.dash <= 0f) tr("off") else "${n.dash.roundToInt()}") { v ->
            val d = if (v < 1f) 0f else v
            state.updateSelected("dash") { it.copy(dash = d, dashGap = if (it.dashGap <= 0f) d else it.dashGap) }
        }
        if (n.dash > 0f) LabeledSlider(tr("dash_gap"), n.dashGap, 1f..40f, "${n.dashGap.roundToInt()}") { v ->
            state.updateSelected("dashGap") { it.copy(dashGap = v) }
        }
    }
}

/** Режим наложения и зацикленная анимация слоя. */
@Composable
fun BlendLoopControl(state: EditorState, sel: List<Node>) {
    val n = sel.firstOrNull() ?: return
    Choice("blend_mode", listOf("bm_normal", "bm_multiply", "bm_screen", "bm_overlay", "bm_darken", "bm_lighten", "bm_difference"), n.blend) { v ->
        state.updateSelected("blendMode") { it.copy(blend = v) }
    }
    Choice("loop_anim", listOf("off", "loop_spin", "loop_pulse", "loop_jump", "loop_fade", "loop_grow"), n.loop) { v ->
        // несколько слоёв сразу получают сдвиг по фазе, чтобы шли волной
        val order = state.selectedNodes().map { it.id }
        state.updateSelected("loop") { it.copy(loop = v, loopPhase = if (order.size > 1) order.indexOf(it.id).coerceAtLeast(0).toFloat() / order.size else 0f) }
    }
    if (n.loop != 0) LabeledSlider(tr("loop_period"), n.loopMs.toFloat(), 200f..3000f, "${n.loopMs} ms") { v ->
        state.updateSelected("loopMs") { it.copy(loopMs = (v / 50f).roundToInt() * 50) }
    }
}
