package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.anim.AnimTemplates
import github.qwenz.vexel.anim.MotionSlot
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.FilledTonalButton
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.VexelSwitch
import github.qwenz.vexel.ui.common.adaptiveShape

/** Список слотов выбранного слоя (или всех слоёв экрана, когда ничего не выбрано). */
@Composable
internal fun SlotList(state: EditorState, openCatalog: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val target = state.motionTarget
    val doc = state.motionDoc()
    val all = state.pageSlots()
    val shown = if (target == null || state.selection.isEmpty()) all else all.filter { it.target == target }
    val targeted = target != null && state.selection.isNotEmpty()

    if (state.nodes.any { it.id == state.selection.firstOrNull() && it.group.isNotEmpty() }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VexelSwitch(state.motionGroup, { state.motionGroup = it })
            Text(tr("motion_group"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
    Text(
        if (targeted) doc.targetName(target!!) else trOr("slot_all", "Все слоты экрана"),
        style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
    if (targeted) {
        // быстрые шаблоны: один тап - и в слоте уже есть движение
        val quick = remember { listOf("emerge", "fade-in", "slide-up", "pop-in", "pulse", "spin").mapNotNull { id -> AnimTemplates.list.firstOrNull { it.id == id } } }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            for (tpl in quick) FilterChip(selected = false, onClick = {
                // несколько слоёв выделено - шаблон ложится каскадом с задержкой
                if (state.selection.size > 1 && applyTemplateCascade(state, tpl) > 0) return@FilterChip
                applyTemplateToSlot(state, tpl)
            }, label = { Text(trOr("tpl_" + tpl.id, tpl.name)) })
            FilterChip(selected = false, onClick = { openCatalog("all") }, label = { Text(tr("tpl_catalog")) })
        }
        val clip = state.slotClipboard
        if (clip != null && clip.isNotEmpty()) {
            val n = if (state.selection.size > 1) state.selection.size else 1
            FilledTonalButton(onClick = { state.pasteSlots() }, modifier = Modifier.fillMaxWidth()) {
                Text(trOr("slot_paste", "Вставить анимацию") + " (" + clip.size + ")" + if (n > 1) " → " + n else "")
            }
        }
    }
    for (slot in shown) SlotCard(state, slot, if (targeted) null else doc.targetName(slot.target))
    if (targeted) {
        Button(onClick = { state.createSlot(target!!) }, modifier = Modifier.fillMaxWidth()) { Text("+ " + trOr("slot_new", "Новый пустой слот")) }
        if (shown.isEmpty()) Text(
            trOr("slot_hint", "Слот - это отрезок времени слоя. Создайте пустой слот, потом запишите в него движение."),
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
        )
    } else {
        Text(tr("motion_pick"), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
}

@Composable
private fun SlotCard(state: EditorState, slot: MotionSlot, layer: String?) {
    val c = MaterialTheme.colorScheme
    val dur = state.motion.durationMs.coerceAtLeast(1)
    val content = if (slot.isEmpty) trOr("slot_empty", "Пусто - нажмите, чтобы записать")
    else slot.tracks.map { propLabel(it.prop) }.distinct().joinToString(", ")
    Column(
        Modifier.fillMaxWidth().clip(adaptiveShape(14.dp)).background(c.surfaceContainerHighest)
            .clickable { state.openSlot(slot.id) }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (layer == null) slotLabel(state, slot) else "$layer · ${slotLabel(state, slot)}",
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(content, style = MaterialTheme.typography.bodySmall, color = if (slot.isEmpty) c.primary else c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${secText(slot.start)} - ${secText(slot.end)}", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val k = size.width / dur
            val r = CornerRadius(size.height / 2)
            drawRoundRect(c.outlineVariant.copy(alpha = 0.6f), cornerRadius = r)
            drawRoundRect(
                if (slot.isEmpty) c.primary.copy(alpha = 0.35f) else c.primary,
                Offset(slot.start * k, 0f), Size((slot.len * k).coerceAtLeast(size.height), size.height), r,
            )
        }
    }
}
