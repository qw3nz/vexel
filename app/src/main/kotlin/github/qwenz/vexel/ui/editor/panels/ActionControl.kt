package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.OutlinedButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import github.qwenz.vexel.ui.common.FilterChip
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.SectionTitle

private val kinds = listOf("", "goto", "back", "toggle", "url")

private fun kindOf(a: String): String = if (a.isEmpty()) "" else a.substringBefore(':')

/** Действие слоя при нажатии (работает в режиме 'Играть'): перейти на экран, назад, показать или скрыть слой, открыть ссылку. */
@Composable
fun ActionControl(state: EditorState, n: Node) {
    val kind = kindOf(n.action)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(tr("action"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in kinds) {
                FilterChip(
                    selected = kind == k,
                    onClick = {
                        // при смене вида подставляем разумное значение по умолчанию
                        val a = when (k) {
                            "goto" -> state.pages.firstOrNull { it.id != state.pages.getOrNull(state.activePage)?.id }?.let { "goto:${it.id}" } ?: ""
                            "back" -> "back"
                            "toggle" -> state.nodes.firstOrNull { it.id != n.id }?.let { "toggle:${it.id}" } ?: ""
                            "url" -> "url:"
                            else -> ""
                        }
                        state.updateSelected("action") { it.copy(action = a) }
                    },
                    label = { Text(tr(if (k.isEmpty()) "action_none" else "action_$k")) },
                )
            }
        }
        when (kind) {
            "goto" -> Picker(
                current = state.pages.firstOrNull { "goto:${it.id}" == n.action }?.name ?: tr("action_pick"),
                items = state.pages.filter { it.id != state.pages.getOrNull(state.activePage)?.id }.map { it.name to "goto:${it.id}" },
            ) { a -> state.updateSelected("action") { it.copy(action = a) } }
            "toggle" -> Picker(
                current = state.nodes.firstOrNull { "toggle:${it.id}" == n.action }?.name ?: tr("action_pick"),
                items = state.nodes.filter { it.id != n.id }.map { it.name.ifBlank { tr("layer") } to "toggle:${it.id}" },
            ) { a -> state.updateSelected("action") { it.copy(action = a) } }
            "url" -> OutlinedTextField(
                value = n.action.removePrefix("url:"), singleLine = true, modifier = Modifier.fillMaxWidth(),
                onValueChange = { v -> state.updateSelected("action") { it.copy(action = "url:$v") } },
                label = { Text(tr("action_url_hint")) },
            )
        }
    }
}

@Composable
private fun Picker(current: String, items: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    github.qwenz.vexel.ui.common.VexelMenu(open, { open = it }, anchor = { toggle ->
        OutlinedButton(onClick = toggle, modifier = Modifier.fillMaxWidth()) { Text(current, maxLines = 1) }
    }) {
        for ((name, value) in items) item(name, onClick = { open = false; onPick(value) }, checked = name == current)
    }
}

/** Как слой появляется и исчезает в игре, когда его показывает или скрывает действие другого слоя. */
@Composable
fun AppearControl(state: EditorState, n: Node) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(tr("appear"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (t in github.qwenz.vexel.data.AppearAnim.TYPES) {
                FilterChip(
                    selected = n.appear == t,
                    onClick = { state.updateSelected("appear") { it.copy(appear = t) } },
                    label = { Text(tr("appear_$t")) },
                )
            }
        }
        if (n.appear != 0) {
            Text(tr("appear_spring"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (sp in 0..3) {
                    FilterChip(
                        selected = n.appearSpring == sp,
                        onClick = { state.updateSelected("appear") { it.copy(appearSpring = sp) } },
                        label = { Text(tr("appear_spring_$sp")) },
                    )
                }
            }
        }
    }
}
