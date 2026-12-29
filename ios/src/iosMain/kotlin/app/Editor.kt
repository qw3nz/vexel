package github.qwenz.vexel.ios

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.AlignMode
import github.qwenz.vexel.data.AlignTo
import github.qwenz.vexel.data.AppleComponents
import github.qwenz.vexel.data.ComponentDef
import github.qwenz.vexel.data.Components
import github.qwenz.vexel.data.DesignPalette
import github.qwenz.vexel.data.ExpressiveComponents
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.data.ProjectStore
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.data.scaledBy
import github.qwenz.vexel.data.withTextSize
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.shapes.ShapeLibrary
import github.qwenz.vexel.ui.editor.EditorCanvas
import github.qwenz.vexel.ui.editor.EditorState
import github.qwenz.vexel.ui.editor.Gestures
import github.qwenz.vexel.ui.editor.commitPen
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

enum class Panel { NONE, ADD, LAYERS, PROPS, SCREENS }

/** Для снимков в симуляторе: аргумент panel:<имя> открывает панель сразу, выделив верхний слой. */
var startPanel = Panel.NONE

/** Для проверки в симуляторе: аргумент demo добавляет слой, чтобы прошли правка и автосохранение. */
var startDemo = false

/** Редактор: холст и жесты те же, что на Android; панели свои, компактные под телефон. */
@Composable
fun Editor(initial: Project, store: ProjectStore, back: () -> Unit) {
    val state = remember(initial) { EditorState(initial) }
    val gestures = remember { Gestures(android.content.SharedPreferences()) }
    var panel by remember { mutableStateOf(startPanel) }
    LaunchedEffect(state) {
        if (startDemo) { startDemo = false; delay(3000); insert(state, NodeKind.ELLIPSE, 120f, 120f, "Эллипс") }
        if (startPanel != Panel.NONE) state.nodes.lastOrNull { it.visible && !it.locked }?.let { state.select(setOf(it.id)) }
    }
    var editText by remember { mutableStateOf<String?>(null) }
    val density = LocalDensity.current.density

    fun save() { if (state.rev > 0) store.save(state.toProject()) }
    // автосохранение: новая правка отменяет ожидание предыдущей
    LaunchedEffect(state) {
        snapshotFlow { state.rev }.drop(1).collectLatest { delay(600); save() }
    }
    DisposableEffect(state) { onDispose { save() } }

    LaunchedEffect(state.viewSize, state.fitted) {
        if (!state.fitted && state.viewSize.width > 0) state.fit(0f, 0f, 16 * density)
    }
    LaunchedEffect(state.flashId) {
        if (state.flash != null) { delay(1200); state.flash = null }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Action("Назад") { save(); back() }
            Text(state.name, Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Action("Экраны ${state.activePage + 1}/${state.pages.size}") { panel = toggle(panel, Panel.SCREENS) }
            Action("↶") { state.undo() }
            Action("↷") { state.redo() }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            EditorCanvas(
                state = state,
                onEditText = { editText = it },
                onOpenStyle = { panel = Panel.PROPS },
                modifier = Modifier.fillMaxSize(),
                onLongPressEmpty = { panel = Panel.ADD },
                gestures = gestures,
            )
            state.flash?.let {
                Surface(Modifier.align(Alignment.TopCenter).padding(8.dp), shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface) {
                    Text(it, Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                }
            }
        }
        if (state.penOn) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.penFree) "Карандаш: ведите пальцем" else "Перо: ставьте точки", Modifier.weight(1f).padding(start = 12.dp),
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!state.penFree) Action("Замкнуть", state.penClosed) { state.penClosed = !state.penClosed }
            Action(if (state.penFree) "Готово" else "Добавить") { if (state.penFree) state.cancelPen() else commitPen(state) }
            if (!state.penFree) Action("Отмена") { state.cancelPen() }
        }
        if (panel != Panel.NONE) Surface(Modifier.fillMaxWidth().height(260.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            when (panel) {
                Panel.ADD -> AddPanel(state) { panel = Panel.NONE }
                Panel.LAYERS -> LayersPanel(state)
                Panel.PROPS -> PropsPanel(state) { editText = it }
                Panel.SCREENS -> ScreensPanel(state)
                Panel.NONE -> {}
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Action("Добавить", panel == Panel.ADD) { panel = toggle(panel, Panel.ADD) }
            Action("Слои", panel == Panel.LAYERS) { panel = toggle(panel, Panel.LAYERS) }
            Action("Свойства", panel == Panel.PROPS) { panel = toggle(panel, Panel.PROPS) }
            Action("Выбор нескольких", state.multi) { state.multi = !state.multi }
            if (state.selection.isNotEmpty()) {
                Action("Копия") { state.duplicateSelected() }
                Action("Удалить") { state.deleteSelected() }
            }
            Action("Вписать") { state.fitted = false }
        }
    }

    editText?.let { id ->
        val node = state.nodes.firstOrNull { it.id == id }
        if (node == null) editText = null
        else {
            var text by remember(id) { mutableStateOf(node.text) }
            AlertDialog(
                onDismissRequest = { editText = null },
                title = { Text("Текст") },
                text = { OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth()) },
                confirmButton = {
                    TextButton(onClick = { state.updateNode(id) { it.copy(text = text).withTextSize() }; editText = null }) { Text("Готово") }
                },
                dismissButton = { TextButton(onClick = { editText = null }) { Text("Отмена") } },
            )
        }
    }
}

private fun toggle(current: Panel, next: Panel) = if (current == next) Panel.NONE else next

@Composable
private fun Action(label: String, active: Boolean = false, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme
    Text(
        label,
        Modifier.clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 13.dp),
        color = if (active) color.tertiary else color.primary,
        maxLines = 1,
    )
}

@Composable
private fun Chips(content: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }

// ---------------------------------------------------------------- добавление

private fun origin(state: EditorState, w: Float, h: Float): Pair<Float, Float> {
    var c = state.viewCenterDoc()
    if (c.x < 0f || c.y < 0f || c.x > state.width || c.y > state.height) c = androidx.compose.ui.geometry.Offset(state.width / 2f, state.height / 2f)
    val k = (state.nodes.size % 5) * 8f
    return c.x - w / 2f + k to c.y - h / 2f + k
}

private fun insert(state: EditorState, kind: NodeKind, w: Float, h: Float, name: String, shapeId: String = "") {
    val (x, y) = origin(state, w, h)
    val token = DesignPalette.nextToken(state.nodes.size)
    state.addNodes(
        state.styled(
            listOf(
                Node(
                    newId(), kind, name, x, y, w, h, fill = state.tone.color(token), fillToken = token,
                    corner = if (kind == NodeKind.RECT) 16f else 0f, shapeId = shapeId, ratioLock = kind == NodeKind.SHAPE,
                ),
            ),
        ),
    )
}

private fun insertText(state: EditorState) {
    val dark = androidx.compose.ui.graphics.Color(state.background).let { it.red + it.green + it.blue < 1.5f }
    val n = Node(
        newId(), NodeKind.TEXT, "Текст", 0f, 0f, 1f, 1f, fill = if (dark) -1 else 0xFF1D1B20.toInt(),
        text = "Текст", fontSize = 24f, weight = 500, ratioLock = true,
    ).withTextSize()
    val (x, y) = origin(state, n.w, n.h)
    state.addNodes(state.styled(listOf(n.copy(x = x, y = y))))
}

private fun insert(state: EditorState, c: ComponentDef) {
    val k = state.componentScaleFactor()
    val (x, y) = origin(state, c.w * k, c.h * k)
    state.addNodes(state.styled(c.build(x, y, newId(), state.tone).scaledBy(k, x, y)))
}

@Composable
private fun AddPanel(state: EditorState, done: () -> Unit) {
    val groups = remember {
        listOf(
            "Все" to Components.all,
            "Expressive" to ExpressiveComponents.list,
            "iOS" to AppleComponents.list,
            "Glasmio" to AppleComponents.glasmio,
        )
    }
    var tab by remember { mutableStateOf(-1) }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Chips {
            FilterChip(tab == -1, { tab = -1 }, { Text("Фигуры") })
            groups.forEachIndexed { i, g -> FilterChip(tab == i, { tab = i }, { Text(g.first) }) }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (tab == -1) {
                item { Line("Прямоугольник") { insert(state, NodeKind.RECT, 160f, 96f, "Прямоугольник"); done() } }
                item { Line("Эллипс") { insert(state, NodeKind.ELLIPSE, 120f, 120f, "Эллипс"); done() } }
                item { Line("Текст") { insertText(state); done() } }
                item { Line("Перо") { state.startPen(); done() } }
                item { Line("Карандаш") { state.startPen(); state.penFree = true; state.penSmooth = true; state.penClosed = false; done() } }
                items(ShapeLibrary.all) { s ->
                    val name = trOr("shape.${s.id}", s.defaultName)
                    Line(name) { insert(state, NodeKind.SHAPE, 128f, 128f, name, s.id); done() }
                }
            } else items(groups[tab].second) { c -> Line(c.name) { insert(state, c); done() } }
        }
    }
}

@Composable
private fun Line(text: String, onClick: () -> Unit) =
    Text(text, Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 11.dp), color = MaterialTheme.colorScheme.onSurface)

// ---------------------------------------------------------------- слои

@Composable
private fun LayersPanel(state: EditorState) {
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        if (state.selection.isNotEmpty()) Chips {
            Action("Выше") { state.reorder(forward = true, toEnd = false) }
            Action("Ниже") { state.reorder(forward = false, toEnd = false) }
            Action("Наверх") { state.reorder(forward = true, toEnd = true) }
            Action("Вниз") { state.reorder(forward = false, toEnd = true) }
            if (state.selection.size > 1) Action("Сгруппировать") { state.group() }
            if (state.hasGroupSelected()) Action("Разгруппировать") { state.ungroup() }
        }
        val list = state.nodes.asReversed()
        if (list.isEmpty()) Text("Слоёв нет", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(Modifier.fillMaxSize()) {
            items(list, key = { it.id }) { n ->
                val selected = n.id in state.selection
                Row(
                    Modifier.fillMaxWidth().background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .clickable { if (state.multi) state.toggle(n.id) else state.selection = setOf(n.id) }.padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (n.kind == NodeKind.TEXT) n.text else n.name, Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (n.visible) 1f else 0.4f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Action(if (n.visible) "Скрыть" else "Показать") { state.toggleVisible(n.id) }
                    Action(if (n.locked) "Открепить" else "Закрепить") { state.toggleLock(n.id) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- свойства

private val swatches = listOf(
    0x00000000, 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFF8E8E93.toInt(), 0xFFFF3B30.toInt(), 0xFFFF9500.toInt(), 0xFFFFCC00.toInt(),
    0xFF34C759.toInt(), 0xFF00C7BE.toInt(), 0xFF007AFF.toInt(), 0xFF5856D6.toInt(), 0xFFAF52DE.toInt(), 0xFFFF2D55.toInt(),
)

@Composable
private fun Swatches(state: EditorState, selected: Int, pick: (color: Int, token: Int) -> Unit) {
    Chips {
        // сначала цвета темы проекта (слой остаётся привязан к токену), потом обычные
        for (i in 0 until 6) {
            val token = DesignPalette.nextToken(i)
            Swatch(state.tone.color(token), selected) { pick(state.tone.color(token), token) }
        }
        for (c in swatches) Swatch(c, selected) { pick(c, -1) }
    }
}

@Composable
private fun Swatch(argb: Int, selected: Int, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(Color(argb))
            .border(if (argb == selected) 3.dp else 1.dp, if (argb == selected) scheme.primary else scheme.outline, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { if (argb == 0) Text("×", color = scheme.onSurface) }
}

@Composable
private fun Value(label: String, value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label ${value.roundToInt()}", Modifier.weight(0.42f), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Slider(value.coerceIn(range.start, range.endInclusive), change, Modifier.weight(0.58f), valueRange = range)
    }
}

@Composable
private fun Title(text: String) =
    Text(text, Modifier.padding(top = 10.dp, bottom = 6.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)

@Composable
private fun PropsPanel(state: EditorState, editText: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).verticalScroll(rememberScrollState())) {
        val n = state.selectedNodes().firstOrNull()
        if (n == null) {
            Title("Фон листа")
            Swatches(state, state.background) { c, token -> state.updateBackground(c, token) }
            return@Column
        }
        if (n.kind == NodeKind.TEXT) {
            Action("Изменить текст") { editText(n.id) }
            Value("Размер", n.fontSize, 8f..120f) { v -> state.updateSelected("fs") { if (it.kind == NodeKind.TEXT) it.copy(fontSize = v, textTok = 0f).withTextSize() else it } }
            Chips {
                for ((label, w) in listOf("Обычный" to 400, "Средний" to 500, "Жирный" to 700))
                    FilterChip(n.weight == w, { state.updateSelected { it.copy(weight = w).let { m -> if (m.kind == NodeKind.TEXT) m.withTextSize() else m } } }, { Text(label) })
            }
        }
        Title("Заливка")
        Swatches(state, n.fill) { c, token -> state.updateSelected { it.copy(fill = c, fillToken = token) } }
        Title("Обводка")
        Swatches(state, n.stroke) { c, token ->
            state.updateSelected { it.copy(stroke = c, strokeToken = token, strokeWidth = if (c != 0 && it.strokeWidth == 0f) 2f else it.strokeWidth) }
        }
        Value("Толщина", n.strokeWidth, 0f..24f) { v -> state.updateSelected("sw") { it.copy(strokeWidth = v) } }
        Title("Вид")
        Value("Прозрачность, %", (1f - n.opacity) * 100f, 0f..100f) { v -> state.updateSelected("op") { it.copy(opacity = 1f - v / 100f) } }
        if (n.kind == NodeKind.RECT || n.kind == NodeKind.IMAGE)
            Value("Скругление", n.corner, 0f..minOf(n.w, n.h) / 2f) { v -> state.updateSelected("corner") { it.copy(corner = v, cornerTok = 0f, cTL = -1f, cTR = -1f, cBR = -1f, cBL = -1f) } }
        Value("Поворот", n.rotation, -180f..180f) { v -> state.updateSelected("rot") { it.copy(rotation = v) } }
        Value("Тень", n.shadowBlur, 0f..60f) { v -> state.updateSelected("shadow") { it.copy(shadowBlur = v) } }
        Title("Выравнивание")
        Chips {
            for ((label, mode) in listOf("Слева" to AlignMode.LEFT, "Центр" to AlignMode.H_CENTER, "Справа" to AlignMode.RIGHT, "Сверху" to AlignMode.TOP, "Середина" to AlignMode.V_CENTER, "Снизу" to AlignMode.BOTTOM))
                Action(label) { state.align(mode, if (state.selection.size > 1) AlignTo.SELECTION else AlignTo.CANVAS) }
        }
    }
}

// ---------------------------------------------------------------- экраны

@Composable
private fun ScreensPanel(state: EditorState) {
    fun show(i: Int) { state.switchPage(i); state.fitted = false }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Chips {
            Action("Новый") { state.addPage(false); state.fitted = false }
            Action("Копия текущего") { state.addPage(true); state.fitted = false }
            if (state.pages.size > 1) Action("Удалить текущий") { state.deletePage(state.activePage); state.fitted = false }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(state.pages.size) { i ->
                Line(state.pages[i].name + if (i == state.activePage) "  •" else "") { show(i) }
            }
        }
    }
}
