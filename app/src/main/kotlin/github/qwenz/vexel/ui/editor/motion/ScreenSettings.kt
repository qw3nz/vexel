package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.render.Transitions
import github.qwenz.vexel.ui.common.AlertDialog
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import kotlin.math.roundToInt

internal fun secText(ms: Int): String = String.format(java.util.Locale.US, "%.2f", ms / 1000f)

/** Настройки всего экрана: переход на другой экран, растягивание по времени, видео. */
@Composable
internal fun ScreenSettings(state: EditorState, onVideo: () -> Unit, openCatalog: () -> Unit) {
    Text(tr("motion_jump"), style = MaterialTheme.typography.labelLarge)
    val jump = state.currentJump()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = jump == null, onClick = { state.setJump(null) }, label = { Text(tr("motion_jump_none")) })
        state.pages.forEachIndexed { i, pg ->
            if (i == state.activePage) return@forEachIndexed
            FilterChip(selected = jump?.to == pg.id, onClick = { state.setJump(pg.id) }, label = { Text(pg.name) })
        }
    }
    if (jump != null) {
        Text(tr("motion_jump_at", secText(jump.t)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (d in listOf(-500, -100, 100, 500, 1000)) {
                FilterChip(selected = false, onClick = { state.nudgeJump(d) },
                    label = { Text((if (d > 0) "+" else "") + secText(d) + " " + tr("sec_short")) })
            }
        }
    }
    ScreenFx(state, openCatalog)
    Text(trOr("motion_stretch", "Растянуть по времени"), style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((label, k) in listOf("x0.5" to 0.5f, "x0.75" to 0.75f, "x1.25" to 1.25f, "x1.5" to 1.5f, "x2" to 2f, "x3" to 3f)) {
            FilterChip(selected = false, onClick = { state.stretchMotion(k) }, label = { Text(label) }, enabled = !state.motion.isEmpty)
        }
    }
    Button(onClick = onVideo, enabled = state.motion.tracks.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text(tr("motion_video")) }
}

/** Эффект при смене экрана: работает в игре (кнопки и автопереход) и в видео. */
@Composable
private fun ScreenFx(state: EditorState, openCatalog: () -> Unit) {
    val i = state.activePage
    val pg = state.pages.getOrNull(i)
    if (pg == null || state.pages.size < 2) {
        Text(trOr("fx_need_pages", "Нужно хотя бы два экрана: добавьте экран в списке экранов."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Text("${trOr("fx_from", "Эффект при уходе с экрана")}: ${pg.name}", style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = false, onClick = openCatalog, label = { Text(trOr("fx_catalog", "Каталог переходов")) })
        FilterChip(selected = pg.transition.isEmpty(), onClick = { state.setPageTransition(i, "") }, label = { Text(trOr("fx_none", "Без эффекта")) })
        for ((id, name) in Transitions.all) {
            if (Transitions.isMorph(id)) continue
            FilterChip(selected = pg.transition == id, onClick = { state.setPageTransition(i, id) }, label = { Text(trOr("trn_$id", name)) })
        }
    }
    val curMs = pg.transitionMs.takeIf { it > 0 } ?: 450
    Text(trOr("fx_time", "Длительность эффекта"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (v in listOf(250, 450, 700, 1000, 1500, 2500)) {
            FilterChip(selected = curMs == v, onClick = { state.setPageTransition(i, pg.transition, v) }, label = { Text(secText(v)) })
        }
    }
}

/** Ввод длительности всей анимации точным числом и быстрые значения. */
@Composable
internal fun DurationDialog(state: EditorState, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(secText(state.motion.durationMs)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(trOr("motion_duration", "Длительность анимации")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(text, { text = it }, singleLine = true, label = { Text(trOr("blk_len_s", "Секунды")) })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (s in listOf(1, 2, 3, 5, 8, 10, 15)) FilterChip(selected = false, onClick = { text = s.toString() }, label = { Text("$s") })
                }
            }
        },
        confirmButton = {
            TextButton({
                val v = text.replace(',', '.').toFloatOrNull()
                if (v != null) state.setMotionDuration((v * 1000).roundToInt())
                onDismiss()
            }) { Text(trOr("ok", "Готово")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(trOr("cancel", "Отмена")) } },
    )
}
