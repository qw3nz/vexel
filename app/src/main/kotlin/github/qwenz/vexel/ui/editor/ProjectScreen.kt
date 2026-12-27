package github.qwenz.vexel.ui.editor

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.AppController
import github.qwenz.vexel.data.DesignCheck
import github.qwenz.vexel.data.Library
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.ProjectColors
import github.qwenz.vexel.data.ProjectStyle
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.render.Fonts
import github.qwenz.vexel.ui.common.ColorPickerDialog
import github.qwenz.vexel.ui.common.FilledTonalButton
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.OutlinedButton
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.ProjectThumb
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.theme.DsShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.draw.shadow
import github.qwenz.vexel.ui.common.SettingsGroup
import github.qwenz.vexel.ui.common.SettingsRow
import kotlin.math.roundToInt
import java.util.Locale

/** Настройки всего проекта на отдельном экране: всё, что относится ко всем экранам сразу, а не к выделенному слою. */
@Composable
fun ProjectScreen(visible: Boolean, state: EditorState, controller: AppController, onClose: () -> Unit, onScreens: () -> Unit, onCheck: () -> Unit) {
    FullScreen(
        visible, onClose, tr("project_settings"), flash = state.flash,
        actions = {
            QIconButton(Ico.Undo, { state.undo() }, label = tr("undo"), plain = true, enabled = state.undoCount > 0)
            QIconButton(Ico.Redo, { state.redo() }, label = tr("redo"), plain = true, enabled = state.redoCount > 0)
        },
    ) {
        val settled = LocalScreenSettled.current
        // какая строка раскрыта; одна за раз, чтобы экран не расползался
        var openRow by remember { mutableStateOf("") }
        fun toggle(key: String) { openRow = if (openRow == key) "" else key }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Hero(state, onClose)
            SettingsGroup(tr("project_name")) { NameField(state) }

            SettingsGroup(tr("screens")) {
                SettingsRow(Ico.Screens, Color(0xFF0A84FF), tr("screens_all"), "${state.pages.size}", first = true, onClick = onScreens)
                SettingsRow(Ico.Copy, Color(0xFF5E5CE6), tr("screens_copy_all"), onClick = { state.copyScreens(state.pages.indices.toList()) })
                val clip = Library.screens
                if (clip != null) SettingsRow(Ico.Paste, Color(0xFF30B0C7), tr("paste_n", clip.pages.size), onClick = { state.pasteScreens() })
            }

            SettingsGroup(tr("style_title")) {
                Box(Modifier.padding(14.dp)) { StylePicker(state, controller, settled) }
            }

            SettingsGroup(tr("project_look")) {
                val colors = remember(state.rev, state.activePage) { ProjectColors.used(state.allPages().flatMap { it.nodes }).take(24) }
                SettingsRow(Ico.Fill, Color(0xFFFF375F), tr("project_colors"), "${colors.size}", first = true, expanded = openRow == "colors", onClick = { toggle("colors") }) {
                    Colors(state)
                }
                SettingsRow(Ico.Font, Color(0xFFFF9F0A), tr("project_font"), expanded = openRow == "font", onClick = { toggle("font") }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { FontChoice(state) }
                }
                SettingsRow(Ico.Gradient, Color(0xFFBF5AF2), tr("project_tone"), if (state.tone.dark) tr("tone_dark_short") else tr("tone_light_short"),
                    expanded = openRow == "tone", onClick = { toggle("tone") }) {
                    ToneSection(state, header = false)
                }
                SettingsRow(Ico.Rect, Color(0xFF34C759), tr("canvas"), "${state.width.roundToInt()} × ${state.height.roundToInt()}",
                    expanded = openRow == "canvas", onClick = { toggle("canvas") }) {
                    CanvasSettings(state, tone = false, header = false)
                }
            }

            SettingsGroup(tr("check_title")) { CheckRow(state, settled, onCheck) }
        }
    }
}

/** Крупные превью экранов проекта; нажатие открывает экран. */
@Composable
private fun Hero(state: EditorState, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val screens = remember(state.pages, state.rev, state.activePage) { state.toProject().pageProjects() }
    Column(
        Modifier.fillMaxWidth().clip(adaptiveShape(32.dp))
            .background(scheme.surfaceContainerHigh)
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // экраны стоят веером: открытый посередине
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), contentPadding = PaddingValues(horizontal = 18.dp),
            modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(state.pages) { i, page ->
                val active = i == state.activePage
                val h = if (active) 190.dp else 160.dp
                Box(
                    Modifier.height(h).aspectRatio((state.width / state.height).coerceIn(0.45f, 1.6f))
                        .shadow(if (active) 14.dp else 4.dp, adaptiveShape(18.dp)).clip(adaptiveShape(18.dp))
                        .background(scheme.surface).clickable { state.switchPage(i); state.fitted = false; onClose() },
                ) { screens.getOrNull(i)?.let { ProjectThumb(it, inset = 0.dp, maxSide = 420) } }
            }
        }
    }
}

@Composable
private fun NameField(state: EditorState) {
    var text by remember { mutableStateOf(state.name) }
    OutlinedTextField(
        text, { text = it; if (it.isNotBlank()) state.rename(it.trim()) },
        singleLine = true, shape = DsShape.field, modifier = Modifier.fillMaxWidth().padding(12.dp),
    )
}

/** Как выглядел бы открытый экран в стиле [style]. */
private fun preview(base: Project, style: String): Project {
    if (style.isEmpty()) return base
    val tone = ProjectStyle.tone(style, base.tone)
    val (bg, token) = ProjectStyle.background(base.background, base.bgToken, tone)
    return base.copy(
        id = base.id + style, nodes = ProjectStyle.apply(base.nodes, style, tone, base.width, base.height),
        background = bg, bgToken = token, tone = tone,
    )
}

@Composable
private fun StylePicker(state: EditorState, controller: AppController, settled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!controller.labStyles) {
            FilledTonalButton({ controller.updateLabStyles(true) }) { Text(tr("style_enable")) }
            return@Column
        }
        val base = remember(state.rev, state.activePage) {
            val p = state.toProject()
            // пустой открытый экран ничего не покажет: берём первый непустой
            val nodes = p.nodes.ifEmpty { p.pages.firstOrNull { it.nodes.isNotEmpty() }?.nodes.orEmpty() }
            p.copy(nodes = nodes, pages = emptyList(), activePage = 0)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((key, title) in listOf(ProjectStyle.NONE to tr("style_none"), ProjectStyle.IOS to "iOS 26", ProjectStyle.MD3 to "Material 3")) {
                val shown = remember(base, key) { preview(base, key) }
                val selected = state.style == key
                Column(
                    Modifier.weight(1f).clip(adaptiveShape(16.dp)).clickable { state.applyProjectStyle(key) }.padding(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(0.55f).clip(adaptiveShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, adaptiveShape(14.dp)),
                    ) { if (settled) ProjectThumb(shown, inset = 5.dp, maxSide = 320) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (selected) QIcon(Ico.Check, size = 16.dp, tint = MaterialTheme.colorScheme.primary)
                        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckRow(state: EditorState, settled: Boolean, onCheck: () -> Unit) {
    // проверка всех экранов считается после перехода, чтобы он шёл без рывков
    val count = remember(state.rev, state.activePage, settled) {
        if (!settled) null else state.allPages().sumOf { DesignCheck.check(it.nodes, state.width, state.height, state.background).size }
    }
    SettingsRow(
        Ico.Verify, if (count == null || count == 0) Color(0xFF34C759) else Color(0xFFFF453A),
        if (count == null) tr("check_title") else if (count == 0) tr("check_ok") else tr("check_count", count),
        first = true, onClick = if (count != null && count > 0) onCheck else null,
    )
}

@Composable
private fun Colors(state: EditorState) {
    var editing by remember { mutableStateOf<Int?>(null) }
    val colors = remember(state.rev, state.activePage) {
        ProjectColors.used(state.allPages().flatMap { it.nodes }).take(24)
    }
    if (colors.isEmpty()) Text(tr("colors_empty"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(colors, key = { it.first }) { (argb, count) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(Color(argb))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).clickable { editing = argb },
                    )
                    Text(String.format(Locale.US, "#%06X", argb and 0xFFFFFF), style = MaterialTheme.typography.labelSmall)
                    Text("×$count", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    editing?.let { from ->
        ColorPickerDialog(from, onDismiss = { editing = null }, onConfirm = { state.replaceProjectColor(from, it); editing = null })
    }
}

@Composable
private fun FontChoice(state: EditorState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) { Fonts.import(uri) }
            if (name == null) Toast.makeText(context, tr("font_load_failed"), Toast.LENGTH_LONG).show()
            else state.setProjectFont(name)
        }
    }
    // выбранным показывается шрифт, только если им набраны все надписи проекта
    val used = remember(state.rev, state.activePage) {
        state.allPages().flatMap { it.nodes }.filter { it.kind == NodeKind.TEXT }.map { it.font }.distinct()
    }
    val common = used.singleOrNull()
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { FilterChip(selected = common == "", onClick = { state.setProjectFont("") }, label = { Text(tr("system_font")) }) }
        items(Fonts.builtinFonts + Fonts.names.toList()) { f ->
            FilterChip(selected = common == f, onClick = { state.setProjectFont(f) }, label = { Text(Fonts.displayName(f)) })
        }
        item { FilterChip(selected = false, onClick = { picker.launch("*/*") }, label = { Text(tr("add_font")) }) }
    }
}
