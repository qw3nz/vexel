package github.qwenz.vexel.ui.editor

import github.qwenz.vexel.ui.theme.DsShape
import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.common.OutlinedTextField
import github.qwenz.vexel.ui.common.Slider
import github.qwenz.vexel.ui.common.FilledTonalButton
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateDpAsState
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import github.qwenz.vexel.ui.common.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.AlignMode
import github.qwenz.vexel.data.AlignTo
import github.qwenz.vexel.data.Axis
import github.qwenz.vexel.data.ComponentDef
import github.qwenz.vexel.data.Components
import github.qwenz.vexel.data.Library
import github.qwenz.vexel.data.ProjectStyle
import github.qwenz.vexel.data.CornerTokens
import github.qwenz.vexel.data.withScaledCorners
import github.qwenz.vexel.data.withCornerToken
import github.qwenz.vexel.data.DesignPalette
import github.qwenz.vexel.data.MatchDim
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.levels
import github.qwenz.vexel.data.topGroup
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.data.Tok
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.data.TypeScale
import github.qwenz.vexel.data.newId
import github.qwenz.vexel.data.scaledBy
import github.qwenz.vexel.data.withTextSize
import github.qwenz.vexel.render.Assets
import github.qwenz.vexel.render.Fonts
import github.qwenz.vexel.render.ImportedImage
import github.qwenz.vexel.render.appendTo
import github.qwenz.vexel.render.drawNode
import github.qwenz.vexel.render.drawNodes
import github.qwenz.vexel.shapes.ShapeDef
import github.qwenz.vexel.shapes.ShapeLibrary
import github.qwenz.vexel.ui.common.ColorPickerDialog
import github.qwenz.vexel.ui.common.ColorRow
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.UiStyle
import github.qwenz.vexel.ui.common.NumberField
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.PanelSection
import github.qwenz.vexel.ui.common.QIconButton
import github.qwenz.vexel.ui.common.SectionTitle
import github.qwenz.vexel.ui.common.PanelSection
import github.qwenz.vexel.ui.theme.Motion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

// =============================================================== вставка

private fun insertionOrigin(state: EditorState, w: Float, h: Float): Offset {
    var c = state.viewCenterDoc()
    if (c.x < 0f || c.y < 0f || c.x > state.width || c.y > state.height) c = Offset(state.width / 2f, state.height / 2f)
    val k = (state.nodes.size % 5) * 8f
    return Offset(c.x - w / 2f + k, c.y - h / 2f + k)
}

private val ON_SURFACE = 0xFF1D1B20.toInt()

private fun insertRect(state: EditorState) {
    val o = insertionOrigin(state, 160f, 96f)
    state.addNodes(state.styled(listOf(Node(newId(), NodeKind.RECT, tr("rectangle"), o.x, o.y, 160f, 96f,
        fill = state.tone.color(DesignPalette.nextToken(state.nodes.size)), fillToken = DesignPalette.nextToken(state.nodes.size), corner = 16f))))
}

private fun insertEllipse(state: EditorState) {
    val o = insertionOrigin(state, 120f, 120f)
    state.addNodes(listOf(Node(newId(), NodeKind.ELLIPSE, tr("ellipse"), o.x, o.y, 120f, 120f,
        fill = state.tone.color(DesignPalette.nextToken(state.nodes.size)), fillToken = DesignPalette.nextToken(state.nodes.size))))
}

private fun insertText(state: EditorState) {
    val n = Node(newId(), NodeKind.TEXT, tr("text"), 0f, 0f, 1f, 1f, fill = state.tone.color(Tok.ON_SURFACE, ON_SURFACE),
        text = tr("text"), fontSize = 24f, weight = 500, ratioLock = true, fillToken = Tok.ON_SURFACE).withTextSize()
    val o = insertionOrigin(state, n.w, n.h)
    state.addNodes(state.styled(listOf(n.copy(x = o.x, y = o.y))))
}

private fun insertImage(state: EditorState, img: ImportedImage) {
    val maxSide = (min(state.width, state.height) * 0.6f).coerceAtLeast(64f)
    val k = min(maxSide / img.width, maxSide / img.height).coerceAtMost(1f).let { if (it <= 0f) 1f else it }
    val w = (img.width * k).coerceAtLeast(8f); val h = (img.height * k).coerceAtLeast(8f)
    val o = insertionOrigin(state, w, h)
    state.addNodes(listOf(Node(newId(), NodeKind.IMAGE, tr("image"), o.x, o.y, w, h, asset = img.name, ratioLock = true)))
}

/** Картинка на фон листа: слой IMAGE на самом дне, растянут на весь лист (с обрезкой), закреплён, чтобы не мешал. */
private fun insertSheetImage(state: EditorState, img: ImportedImage) {
    val k = kotlin.math.max(state.width / img.width, state.height / img.height).let { if (it <= 0f) 1f else it }
    val w = img.width * k; val h = img.height * k
    val n = Node(newId(), NodeKind.IMAGE, tr("sheet_bg_image"), (state.width - w) / 2f, (state.height - h) / 2f, w, h, asset = img.name, ratioLock = true, locked = true)
    state.edit { listOf(n) + it }
}

/** Вставляет нарисованный контур (слой PATH). Замкнутый заливается, открытый - линия. */
private fun insertPathNode(state: EditorState, d: String, w: Float, h: Float, closed: Boolean, name: String) {
    val o = insertionOrigin(state, w, h)
    val tok = DesignPalette.nextToken(state.nodes.size)
    val c = state.tone.color(tok)
    state.addNodes(listOf(Node(newId(), NodeKind.PATH, name, o.x, o.y, w, h, path = d,
        fill = if (closed) c else 0, fillToken = if (closed) tok else -1, stroke = if (closed) 0 else c, strokeWidth = if (closed) 0f else 4f)))
}

private fun insertShape(state: EditorState, def: ShapeDef) {
    val o = insertionOrigin(state, 128f, 128f)
    state.addNodes(listOf(Node(newId(), NodeKind.SHAPE, def.name, o.x, o.y, 128f, 128f,
        fill = state.tone.color(DesignPalette.nextToken(state.nodes.size)), fillToken = DesignPalette.nextToken(state.nodes.size),
        shapeId = def.id, ratioLock = true)))
}

private fun insertComponent(state: EditorState, c: ComponentDef) {
    val k = state.componentScaleFactor()
    val o = insertionOrigin(state, c.w * k, c.h * k)
    state.addNodes(state.styled(c.build(o.x, o.y, newId(), state.tone).scaledBy(k, o.x, o.y)))
}

/** Для нижнего дока: добавляет текстовый слой и возвращает его id (слой уже выделен). */
fun dockInsertText(state: EditorState): String {
    insertText(state)
    return state.selection.firstOrNull().orEmpty()
}

/** Для меню 'Еще': добавляет прямоугольник-рамку. */
fun dockInsertRect(state: EditorState) = insertRect(state)

/** Выбор картинки из галереи и вставка её слоем. Возвращает функцию, которая открывает выбор. */
@Composable
fun rememberImageInserter(state: EditorState): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val img = withContext(Dispatchers.IO) { Assets.importImage(uri) }
            if (img == null) Toast.makeText(context, tr("image_open_failed"), Toast.LENGTH_SHORT).show()
            else insertImage(state, img)
        }
    }
    return { picker.launch("image/*") }
}

/** [initialTab]: 0 - основа, 1 - фигуры MD3, 2 - компоненты, 3 - иконки. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun InsertPanel(state: EditorState, initialTab: Int = 0) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var category by remember { mutableStateOf(ShapeLibrary.LOADER) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val img = withContext(Dispatchers.IO) { Assets.importImage(uri) }
            if (img == null) Toast.makeText(context, tr("image_open_failed"), Toast.LENGTH_SHORT).show()
            else insertImage(state, img)
        }
    }
    var poly by remember { mutableStateOf(false) }
    if (poly) PolygonDialog({ poly = false }) { d -> insertPathNode(state, d, 128f, 128f, true, tr("polygon_title")); poly = false }
    Column(Modifier.animateContentSize(Motion.smooth()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val tabNames = listOf(tr("tab_basics"), tr("tab_md3_shapes"), tr("tab_components"), tr("tab_icons"))
        if (UiStyle.modern) {
            // Material 3: переключение разделов панели вставки - первичные вкладки (PrimaryTabRow), а не чипы
            androidx.compose.material3.PrimaryScrollableTabRow(selectedTabIndex = tab, containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary, edgePadding = 0.dp) {
                for (i in tabNames.indices) androidx.compose.material3.Tab(
                    selected = tab == i, onClick = { tab = i },
                    text = { Text(tabNames[i], maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall) },
                )
            }
        } else Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in tabNames.indices) FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(tabNames[i]) })
        }
        when (tab) {
            0 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BasicTile(tr("rectangle"), Ico.Rect, Modifier.weight(1f)) { insertRect(state) }
                    BasicTile(tr("ellipse"), Ico.Ellipse, Modifier.weight(1f)) { insertEllipse(state) }
                    BasicTile(tr("text"), Ico.Text, Modifier.weight(1f)) { insertText(state) }
                    BasicTile(tr("image"), Ico.Image, Modifier.weight(1f)) { imagePicker.launch("image/*") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BasicTile(tr("pen_title"), Ico.Edit, Modifier.weight(1f)) { state.startPen() }
                    BasicTile(tr("polygon_title"), Ico.Shapes, Modifier.weight(1f)) { poly = true }
                    Spacer(Modifier.weight(2f))
                }
            }
            1 -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ShapeLibrary.categories) { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(ShapeLibrary.categoryName(c)) })
                    }
                }
                val shapes = ShapeLibrary.inCategory(category)
                for (rowShapes in shapes.chunked(4)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (def in rowShapes) ShapeTile(def, Modifier.weight(1f)) { insertShape(state, def) }
                        repeat(4 - rowShapes.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            3 -> IconGallery(state)
            else -> ComponentsTab(state)
        }
    }
}

private fun catName(k: String) = when (k) {
    "actions" -> "Действия"; "navigation" -> "Навигация"; "containment" -> "Контейнеры"; "communication" -> "Сообщения"
    "selection" -> "Выбор"; "inputs" -> "Ввод"; "apple" -> "iOS"; "glasmio" -> "Glasmio"; else -> k
}

/** Вкладка «Компоненты»: поиск, разделы чипами, в каждый момент показан один раздел (а не сотня плиток сразу). */
@Composable
private fun ComponentsTab(state: EditorState) {
    val query = remember { mutableStateOf("") }
    val groups = Components.groups
    // в проекте со стилем iOS сначала открываются компоненты Apple
    val cat = remember {
        mutableStateOf(if (ProjectStyle.enabled && state.style == ProjectStyle.IOS) "apple" else groups.firstOrNull()?.first.orEmpty())
    }
    var renaming by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val own = Library.own.map { it.toDef() }
    val q = query.value.trim()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (UiStyle.glasmioOn) github.qwenz.vexel.ui.common.GlassSearchField(query.value, { query.value = it }, trOr("comp_search", "Поиск компонента"), Modifier.weight(1f), clearLabel = tr("clear"))
            else OutlinedTextField(
                value = query.value, onValueChange = { query.value = it }, singleLine = true, shape = DsShape.search,
                placeholder = { Text(trOr("comp_search", "Поиск компонента")) }, modifier = Modifier.weight(1f),
            )
            // размер вставляемого компонента: нажатие переключает авто, x1, x2, x3, x4
            FilterChip(
                selected = state.compScale != 0, onClick = { state.compScale = (state.compScale + 1) % 5 },
                label = { Text(if (state.compScale == 0) "x" + state.componentScaleFactor().toString().removeSuffix(".0") else "x${state.compScale}") },
            )
        }
        Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = q.isEmpty() && cat.value == "own", onClick = { cat.value = "own"; query.value = "" }, label = { Text(tr("comp_cat_own")) })
            for ((key, _) in groups.distinctBy { it.first }) FilterChip(
                selected = q.isEmpty() && cat.value == key, onClick = { cat.value = key; query.value = "" },
                label = { Text(trOr("comp_cat_$key", catName(key))) },
            )
        }
        val shown: List<ComponentDef> = if (q.isNotEmpty()) (own + Components.all).filter { it.name.contains(q, ignoreCase = true) || it.id.contains(q, ignoreCase = true) }.take(40)
        else if (cat.value == "own") own
        else groups.filter { it.first == cat.value }.flatMap { it.second }
        androidx.compose.animation.Crossfade(targetState = if (q.isNotEmpty()) "search" else cat.value, animationSpec = androidx.compose.animation.core.tween(180), label = "comp") { _ ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (shown.isEmpty()) Text(
                    if (q.isEmpty() && cat.value == "own") tr("comp_own_empty") else trOr("comp_none", "Ничего не найдено"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                for (rowComps in shown.chunked(2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (c in rowComps) if (c.id.startsWith("user-")) Box(Modifier.weight(1f)) {
                            var more by remember { mutableStateOf(false) }
                            ComponentTile(c, state.tone, Modifier.fillMaxWidth()) { insertComponent(state, c) }
                            Box(Modifier.align(Alignment.TopEnd)) {
                                github.qwenz.vexel.ui.common.VexelMenu(more, { more = it }, anchor = { toggle -> QIconButton(Ico.More, toggle, label = tr("menu"), size = 32.dp, plain = true) }) {
                                    item(tr("rename"), onClick = { more = false; renaming = c.id }, ico = Ico.Edit)
                                    item(tr("delete"), onClick = { more = false; deleting = c.id }, ico = Ico.Delete)
                                }
                            }
                        } else ComponentTile(c, state.tone, Modifier.weight(1f)) { insertComponent(state, c) }
                        if (rowComps.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    renaming?.let { id ->
        ComponentNameDialog(tr("rename"), Library.own.firstOrNull { it.id == id }?.name.orEmpty(), { renaming = null }) { Library.renameOwn(id, it) }
    }
    deleting?.let { id ->
        github.qwenz.vexel.ui.common.AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("comp_delete_q", Library.own.firstOrNull { it.id == id }?.name.orEmpty())) },
            confirmButton = { TextButton({ Library.deleteOwn(id); deleting = null }) { Text(tr("delete")) } },
            dismissButton = { TextButton({ deleting = null }) { Text(tr("cancel")) } },
        )
    }
}

private object PreviewCache {
    private val map = HashMap<Pair<String, Tone>, List<Node>>()
    fun peek(c: ComponentDef, tone: Tone): List<Node>? = synchronized(map) { map[c.id to tone] }
    suspend fun get(c: ComponentDef, tone: Tone): List<Node> {
        peek(c, tone)?.let { return it }
        val built = withContext(Dispatchers.Default) { c.build(0f, 0f, "", tone) }
        synchronized(map) { map[c.id to tone] = built }
        return built
    }
}

/** Плитка: при нажатии мягко чуть уменьшается, без скачков скругления. */
@Composable
private fun Tile(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    if (UiStyle.glasmioOn) {
        github.qwenz.vexel.ui.common.GlasmioTap(onClick, modifier) { content() }
        return
    }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.96f else 1f, androidx.compose.animation.core.tween(120), label = "tile")
    Box(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(DsShape.card).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun BasicTile(label: String, ico: Ico, modifier: Modifier, onClick: () -> Unit) {
    val m3 = UiStyle.modern
    Tile(modifier.height(if (m3) 72.dp else 88.dp), onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            QIcon(ico, tint = MaterialTheme.colorScheme.primary, size = if (m3) 24.dp else 28.dp)
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ShapeTile(def: ShapeDef, modifier: Modifier, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    Tile(modifier.aspectRatio(1f), onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.size(if (UiStyle.modern) 36.dp else 44.dp)) {
                drawPath(def.cubics.appendTo(Path(), 0f, 0f, size.width, size.height), color)
            }
            Text(
                def.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun ComponentTile(c: ComponentDef, tone: Tone, modifier: Modifier, onClick: () -> Unit) {
    // Сборка читает и разбирает SVG иконок: 80 плиток разом на главном потоке подвешивали слабые телефоны
    val nodes by produceState<List<Node>?>(PreviewCache.peek(c, tone), c, tone) { value = PreviewCache.get(c, tone) }
    val m3 = UiStyle.modern
    Tile(modifier.height(if (m3) 82.dp else 96.dp), onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val appear by androidx.compose.animation.core.animateFloatAsState(if (nodes != null) 1f else 0f, androidx.compose.animation.core.tween(200), label = "prev")
            Canvas(Modifier.fillMaxWidth().height(if (m3) 42.dp else 52.dp).padding(horizontal = 12.dp).graphicsLayer { alpha = appear }) {
                val s = min(size.width / c.w, size.height / c.h).coerceAtMost(1f)
                translate((size.width - c.w * s) / 2f, (size.height - c.h * s) / 2f) {
                    scale(s, s, Offset.Zero) { nodes?.let { drawNodes(it) } }
                }
            }
            Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// =============================================================== выравнивание

@Composable
fun AlignPanel(state: EditorState) {
    val count = state.selection.size
    var toCanvas by remember { mutableStateOf(false) }
    val to = if (toCanvas || count < 2) AlignTo.CANVAS else AlignTo.SELECTION
    val enabled = count > 0
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!enabled) {
            Text(
                tr("align_hint"),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("relative_to"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilterChip(selected = to == AlignTo.SELECTION, enabled = count >= 2,
                onClick = { toCanvas = false }, label = { Text(tr("selection")) })
            FilterChip(selected = to == AlignTo.CANVAS, onClick = { toCanvas = true }, label = { Text(tr("canvas_of")) })
        }
        ButtonGroupRow(tr("horizontally"), listOf(
            Act(Ico.AlignLeft, tr("left")) { state.align(AlignMode.LEFT, to) },
            Act(Ico.AlignHCenter, tr("center")) { state.align(AlignMode.H_CENTER, to) },
            Act(Ico.AlignRight, tr("right")) { state.align(AlignMode.RIGHT, to) },
        ), enabled)
        ButtonGroupRow(tr("vertically"), listOf(
            Act(Ico.AlignTop, tr("top")) { state.align(AlignMode.TOP, to) },
            Act(Ico.AlignVCenter, tr("center")) { state.align(AlignMode.V_CENTER, to) },
            Act(Ico.AlignBottom, tr("bottom")) { state.align(AlignMode.BOTTOM, to) },
        ), enabled)
        ButtonGroupRow(tr("distribute"), listOf(
            Act(Ico.DistributeH, tr("horizontally")) { state.distribute(Axis.H) },
            Act(Ico.DistributeV, tr("vertically")) { state.distribute(Axis.V) },
        ), count >= 3)
        ButtonGroupRow(tr("same_size"), listOf(
            Act(Ico.SameWidth, tr("width")) { state.matchSize(MatchDim.WIDTH) },
            Act(Ico.SameHeight, tr("height")) { state.matchSize(MatchDim.HEIGHT) },
        ), count >= 2)
        FilledTonalButton(onClick = { state.centerOnCanvas() }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(tr("center_on_canvas"))
        }
    }
}

private class Act(val ico: Ico, val label: String, val run: () -> Unit)

/** Соединённая группа кнопок (как Connected button group из MD3 Expressive). */
@Composable
private fun ButtonGroupRow(title: String, items: List<Act>, enabled: Boolean) {
    Column {
        SectionTitle(title)
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (a in items) QIconButton(a.ico, a.run, label = a.label, enabled = enabled, size = 52.dp)
            }
        }
    }
}

// =============================================================== слои

@Composable
fun LayersPanel(state: EditorState) {
    if (UiStyle.figma) { FigmaLayersTree(state); return }
    val query = remember { mutableStateOf("") }
    val renameId = remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (state.nodes.isEmpty()) {
            Text(tr("empty_layers"), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.nodes.size > 5 && UiStyle.glasmioOn) github.qwenz.vexel.ui.common.GlassSearchField(query.value, { query.value = it }, trOr("layers_search", "Поиск по слоям"), Modifier.fillMaxWidth(), clearLabel = tr("clear"))
        else if (state.nodes.size > 5) OutlinedTextField(
            value = query.value, onValueChange = { query.value = it },
            label = { Text(trOr("layers_search", "Поиск по слоям")) }, singleLine = true, shape = DsShape.field,
            modifier = Modifier.fillMaxWidth(),
        )
        val q = query.value.trim()
        for (n in state.nodes.asReversed()) {
            if (q.isNotEmpty() && !n.name.contains(q, ignoreCase = true)) continue
            val selected = n.id in state.selection
            Row(
                Modifier.fillMaxWidth().clip(DsShape.tile)
                    .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .pointerInput(n.id) {
                        detectTapGestures(
                            onLongPress = { renameId.value = n.id },
                            onTap = { if (state.multi) state.toggle(n.id) else if (n.levels.isNotEmpty()) state.selectInside(n.id) else state.select(setOf(n.id)) },
                        )
                    }
                    .padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LayerThumb(n)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    if (renameId.value == n.id) OutlinedTextField(
                        value = n.name, onValueChange = { v -> state.updateNode(n.id, "name") { it.copy(name = v) } },
                        singleLine = true, shape = DsShape.field, modifier = Modifier.fillMaxWidth(),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { renameId.value = null }),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    ) else Text(n.name.ifBlank { tr("layer") }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface)
                    if (n.isMask) Text(tr("mask_label"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    else if (n.levels.isNotEmpty()) Text(tr("in_group"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                QIconButton(if (n.visible) Ico.Eye else Ico.EyeOff, { state.toggleVisible(n.id) }, label = tr("visibility"), size = 48.dp)
                QIconButton(if (n.locked) Ico.Lock else Ico.Unlock, { state.toggleLock(n.id) }, label = tr("locking"), size = 48.dp, fill = if (n.locked) 1f else -1f)
            }
        }
    }
}

@Composable
internal fun LayerThumb(n: Node, boxSize: androidx.compose.ui.unit.Dp = 40.dp) {
    Box(Modifier.size(boxSize).clip(DsShape.control).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Canvas(Modifier.size(boxSize).padding(if (boxSize < 36.dp) 3.dp else 6.dp)) {
            val s = min(size.width / n.w, size.height / n.h)
            translate((size.width - n.w * s) / 2f, (size.height - n.h * s) / 2f) {
                scale(s, s, Offset.Zero) { drawNode(n.copy(x = 0f, y = 0f, rotation = 0f, visible = true, opacity = 1f)) }
            }
        }
    }
}

// =============================================================== стиль

@Composable
fun StylePanel(state: EditorState, onProject: () -> Unit, onEditText: (String) -> Unit) {
    val sel = state.selectedNodes()
    if (sel.isEmpty()) {
        // настройки всего проекта живут на отдельном экране; здесь только выделенный слой
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(onProject, Modifier.fillMaxWidth()) { Text(tr("project_settings")) }
        }
        return
    }
    PropsPanel(state, onEditText)
}

/** Настройки компонента с пунктами: количество, размеры, значки. */
@Composable
fun ComponentControls(state: EditorState, pickGroup: String) {
    val cnt = github.qwenz.vexel.data.PickItems.count(state.nodes, pickGroup)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(tr("pick_items") + ": " + cnt, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        github.qwenz.vexel.ui.common.Slider(cnt.toFloat(), { v ->
            val t = Math.round(v)
            if (t != cnt) state.edit("pickcount") { github.qwenz.vexel.data.PickItems.setCount(it, pickGroup, t) }
        }, valueRange = 2f..8f)
    }
    // размеры компонента: высота растит и иконки с подписями, ширина только перераскладывает пункты
    val boxSize = github.qwenz.vexel.data.PickItems.size(state.nodes, pickGroup)
    if (boxSize != null) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LabeledSlider(github.qwenz.vexel.i18n.trOr("pick_width", "Ширина"), boxSize.first, 60f..900f, "${boxSize.first.roundToInt()}") { v ->
                state.edit("pickw") { github.qwenz.vexel.data.PickItems.setWidth(it, pickGroup, v) }
            }
            LabeledSlider(github.qwenz.vexel.i18n.trOr("pick_height", "Высота (вместе с иконками)"), boxSize.second, 20f..260f, "${boxSize.second.roundToInt()}") { v ->
                state.edit("pickh") { github.qwenz.vexel.data.PickItems.setHeight(it, pickGroup, v) }
            }
        }
    }
    // иконка каждого пункта
    var swapItem by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    val iconItems = (0 until 8).filter { github.qwenz.vexel.data.PickItems.hasIcon(state.nodes, pickGroup, it) }
    if (iconItems.isNotEmpty()) {
        Text(github.qwenz.vexel.i18n.trOr("pick_icons", "Иконки пунктов"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(iconItems) { i -> FilterChip(selected = false, onClick = { swapItem = i }, label = { Text("${i + 1}") }) }
        }
    }
    val swapping = swapItem
    if (swapping != null) androidx.compose.ui.window.Dialog(onDismissRequest = { swapItem = null }) {
        androidx.compose.material3.Surface(shape = DsShape.card, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(16.dp)) {
                Text(github.qwenz.vexel.i18n.trOr("pick_icon_for", "Иконка пункта") + " ${swapping + 1}", style = MaterialTheme.typography.titleMedium)
                Box(Modifier.height(8.dp))
                IconGallery(state) { style, name, fill ->
                    val res = github.qwenz.vexel.data.PickItems.swapIcon(state.nodes, state.tone, pickGroup, swapping, style, name, fill)
                    if (res != null) { state.edit("swapicon") { res }; swapItem = null }
                    res != null
                }
            }
        }
    }
    val indNode = state.nodes.firstOrNull { it.group == pickGroup && github.qwenz.vexel.data.PlayMode.glassBase(it.widget) != null }
    if (indNode != null) {
        val on = (github.qwenz.vexel.data.PlayMode.glassBase(indNode.widget) ?: 0f) > 0f
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("pick_pressed"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            github.qwenz.vexel.ui.common.VexelSwitch(on, { v ->
                state.edit("pickpress") { l -> l.map { if (it.id == indNode.id) it.copy(widget = if (v) "pick:ind/g@100" else "pick:ind/g") else it } }
            })
        }
    }
}

// ----------------------------------------------------- отдельные блоки стиля (их же использует быстрая панель)

@Composable
fun FillControl(state: EditorState, sel: List<Node>) {
    if (sel.isEmpty() || sel.all { it.kind == NodeKind.IMAGE }) return
    val n = sel.first()
    ColorRow(
        if (n.kind == NodeKind.TEXT) tr("text_color") else tr("fill"), n.fill, state.tone, n.fillToken,
        onEyedropper = { state.eyedrop = { c -> state.updateSelected("fill") { it.copy(fill = c, fillToken = -1) } } },
    ) { c, t ->
        state.updateSelected("fill") { it.copy(fill = c, fillToken = t) }
    }
}

private fun lighten(argb: Int, k: Float): Int {
    fun ch(v: Int) = (v + (255 - v) * k).toInt().coerceIn(0, 255)
    return (argb and 0xFF000000.toInt()) or (ch((argb shr 16) and 0xFF) shl 16) or (ch((argb shr 8) and 0xFF) shl 8) or ch(argb and 0xFF)
}

private fun supportsShadow(n: Node) = supportsEffects(n) || n.kind == NodeKind.IMAGE

private fun supportsEffects(n: Node) =
    n.kind == NodeKind.RECT || n.kind == NodeKind.ELLIPSE || n.kind == NodeKind.SHAPE || n.kind == NodeKind.PATH

/** Градиент заливки: от основного цвета ко второму. Линейный - с углом, радиальный - от центра. */
@Composable
fun GradientControl(state: EditorState, sel: List<Node>) {
    val n = sel.firstOrNull() ?: return
    if (!supportsEffects(n) && n.kind != NodeKind.TEXT) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(tr("gradient"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((k, label) in listOf(0 to tr("grad_none"), 1 to tr("grad_linear"), 2 to tr("grad_radial"))) {
                FilterChip(
                    selected = n.gradKind == k, label = { Text(label) },
                    onClick = {
                        state.updateSelected("gk") {
                            // при первом включении второй цвет - осветлённый основной, чтобы переход сразу был виден
                            val second = if (k != 0 && it.gradKind == 0 && it.fill2 == 0xFF000000.toInt()) lighten(it.fill, 0.45f) else it.fill2
                            it.copy(gradKind = k, fill2 = second)
                        }
                    },
                )
            }
        }
        if (n.gradKind != 0) {
            ColorRow(
                tr("grad_to"), n.fill2, state.tone,
                onEyedropper = { state.eyedrop = { c -> state.updateSelected("f2") { it.copy(fill2 = c) } } },
            ) { c, _ -> state.updateSelected("f2") { it.copy(fill2 = c) } }
            if (n.gradKind == 1) {
                LabeledSlider(tr("grad_angle"), n.gradAngle, 0f..360f, "${n.gradAngle.roundToInt()} deg") { v ->
                    state.updateSelected("ga") { it.copy(gradAngle = v) }
                }
            }
        }
    }
}

/** Тень и свечение. Тень рисуется только снаружи слоя, поэтому на стекле и прозрачных заливках она не просвечивает. */
@Composable
fun ShadowControl(state: EditorState, sel: List<Node>) {
    val n = sel.firstOrNull() ?: return
    if (!supportsShadow(n)) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LabeledSlider(tr("shadow"), n.shadowBlur, 0f..48f, if (n.shadowBlur < 0.5f) tr("blur_off") else "${n.shadowBlur.roundToInt()}") { v ->
            state.updateSelected("shb") { it.copy(shadowBlur = v) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = false, label = { Text(tr("shadow_soft")) }, onClick = {
                state.updateSelected { it.copy(shadowBlur = 16f, shadowDx = 0f, shadowDy = 6f, shadowColor = 0x40000000) }
            })
            FilterChip(selected = false, label = { Text(tr("shadow_lift")) }, onClick = {
                state.updateSelected { it.copy(shadowBlur = 28f, shadowDx = 0f, shadowDy = 14f, shadowColor = 0x59000000) }
            })
            FilterChip(selected = false, label = { Text(tr("shadow_glow")) }, onClick = {
                state.updateSelected { it.copy(shadowBlur = 26f, shadowDx = 0f, shadowDy = 0f, shadowColor = (it.fill and 0xFFFFFF) or 0x99000000.toInt()) }
            })
        }
        if (n.shadowBlur >= 0.5f) {
            LabeledSlider(tr("shadow_x"), n.shadowDx, -40f..40f, "${n.shadowDx.roundToInt()}") { v ->
                state.updateSelected("shx") { it.copy(shadowDx = v) }
            }
            LabeledSlider(tr("shadow_y"), n.shadowDy, -40f..40f, "${n.shadowDy.roundToInt()}") { v ->
                state.updateSelected("shy") { it.copy(shadowDy = v) }
            }
            ColorRow(tr("shadow_color"), n.shadowColor, state.tone) { c, _ -> state.updateSelected("shc") { it.copy(shadowColor = c) } }
            if (android.os.Build.VERSION.SDK_INT < 28) {
                Text(tr("shadow_old_android"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun StrokeControl(state: EditorState, sel: List<Node>) {
    if (sel.isEmpty() || sel.any { it.kind == NodeKind.TEXT }) return
    val n = sel.first()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ColorRow(
            tr("stroke"), n.stroke, state.tone, n.strokeToken,
            onEyedropper = { state.eyedrop = { c -> state.updateSelected("stroke") { it.copy(stroke = c, strokeToken = -1, strokeWidth = if (it.strokeWidth == 0f) 2f else it.strokeWidth) } } },
        ) { c, t ->
            state.updateSelected("stroke") {
                it.copy(stroke = c, strokeToken = t, strokeWidth = if (it.strokeWidth == 0f && c != 0) 2f else it.strokeWidth)
            }
        }
        if (n.stroke != 0 || n.strokeWidth > 0f) {
            LabeledSlider(tr("stroke_width"), n.strokeWidth, 0f..16f, "${n.strokeWidth.roundToInt()}") { v ->
                state.updateSelected("sw") { it.copy(strokeWidth = v) }
            }
        }
        LineStyleControl(state, sel)
    }
}

@Composable
fun OpacityControl(state: EditorState, sel: List<Node>) {
    val n = sel.firstOrNull() ?: return
    LabeledSlider(tr("opacity"), n.opacity, 0f..1f, "${(n.opacity * 100).roundToInt()}%") { v ->
        state.updateSelected("op") { it.copy(opacity = v) }
    }
}

/** Размытие фона под слоем ('матовое стекло'). Заметно, когда у заливки есть прозрачность. */
@Composable
fun BlurControl(state: EditorState, sel: List<Node>) {
    val n = sel.firstOrNull() ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle(tr("glass_presets"))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val presets = listOf(
                Triple("glass_p_clear", 0f, 0f),
                Triple("glass_p_liquid", 0f, 0.8f),
                Triple("glass_p_frost", 22f, 0f),
            )
            presets.forEach { (key, b, l) ->
                FilterChip(
                    selected = n.blur == b && n.liquid == l, onClick = {
                        state.updateSelected("glass") { it.copy(blur = b, liquid = l) }
                    }, label = { Text(tr(key)) },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                )
            }
        }
        LabeledSlider(tr("backdrop_blur"), n.blur, 0f..48f, if (n.blur < 0.5f) tr("blur_off") else "${n.blur.roundToInt()}") { v ->
            state.updateSelected("blur") { it.copy(blur = v) }
        }
        LabeledSlider(tr("liquid_glass"), n.liquid, 0f..1f, if (n.liquid < 0.01f) tr("blur_off") else "${(n.liquid * 100).roundToInt()}%") { v ->
            state.updateSelected("liquid") { it.copy(liquid = v) }
        }
        if (n.liquid >= 0.01f) {
            LabeledSlider(tr("liquid_depth"), n.lqDepth, 0.2f..3f, "${(n.lqDepth * 100).roundToInt()}%") { v ->
                state.updateSelected("lqdepth") { it.copy(lqDepth = v) }
            }
            LabeledSlider(tr("liquid_power"), n.lqPower, 0f..3f, "${(n.lqPower * 100).roundToInt()}%") { v ->
                state.updateSelected("lqpower") { it.copy(lqPower = v) }
            }
            LabeledSlider(tr("liquid_hl"), n.lqHl, 0f..3f, if (n.lqHl < 0.01f) tr("blur_off") else "${(n.lqHl * 100).roundToInt()}%") { v ->
                state.updateSelected("lqhl") { it.copy(lqHl = v) }
            }
            LabeledSlider(tr("liquid_hlw"), n.lqHlW, 0.3f..5f, "${(n.lqHlW * 100).roundToInt()}%") { v ->
                state.updateSelected("lqhlw") { it.copy(lqHlW = v) }
            }
        }
        LabeledSlider(tr("layer_blur"), n.softBlur, 0f..48f, if (n.softBlur < 0.5f) tr("blur_off") else "${n.softBlur.roundToInt()}") { v ->
            state.updateSelected("softblur") { it.copy(softBlur = v) }
        }
        if (android.os.Build.VERSION.SDK_INT < 31) {
            Text(tr("blur_old_android"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Скругление картинки: те же токены и ползунок радиуса, что у прямоугольника. */
@Composable
fun ImageCornerControl(state: EditorState, n: Node) {
    val maxC = min(n.w, n.h) / 2f
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CornerTokens) { (label, v) ->
                FilterChip(
                    selected = if (v >= 9000f) n.corner >= maxC - 0.5f else if (n.cornerTok > 0f) n.cornerTok == v else n.corner == v,
                    onClick = { state.updateNode(n.id) { it.withCornerToken(v) } },
                    label = { Text(label) },
                )
            }
        }
        LabeledSlider(tr("radius"), n.corner.coerceAtMost(maxC), 0f..maxC.coerceAtLeast(1f), "${min(n.corner, maxC).roundToInt()}") { v ->
            state.updateNode(n.id, "corner") { it.copy(corner = v, cornerTok = 0f) }
        }
    }
}

@Composable
fun CornerControl(state: EditorState, n: Node) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column {
            SectionTitle(tr("corner_tokens"))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // токен 'прилипает': радиус токена считается заново под размер слоя (см. withCornerToken / withScaledCorners), выбранный токен остаётся подсвеченным
                val capC = min(n.w, n.h) / 2f
                items(CornerTokens) { (label, v) ->
                    FilterChip(
                        selected = if (v >= 9000f) n.corner >= capC - 0.5f else if (n.cornerTok > 0f) n.cornerTok == v else n.corner == v,
                        onClick = { state.updateNode(n.id) { it.withCornerToken(v) } },
                        label = { Text(label) },
                    )
                }
            }
        }
        val maxC = min(n.w, n.h) / 2f
        LabeledSlider(tr("radius"), n.corner.coerceAtMost(maxC), 0f..maxC.coerceAtLeast(1f), "${min(n.corner, maxC).roundToInt()}") { v ->
            state.updateNode(n.id, "corner") { it.copy(corner = v, cornerTok = 0f) }
        }
        // каждый угол отдельно: верх-лево, верх-право, низ-право, низ-лево
        val per = n.hasCorners
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(tr("corner_each"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            github.qwenz.vexel.ui.common.VexelSwitch(per, { on ->
                val r = n.corner.coerceAtMost(maxC)
                state.updateNode(n.id) { if (on) it.copy(cTL = r, cTR = r, cBR = r, cBL = r) else it.copy(cTL = -1f, cTR = -1f, cBR = -1f, cBL = -1f) }
            })
        }
        if (per) {
            val q = n.radii()
            val names = listOf("corner_tl", "corner_tr", "corner_br", "corner_bl")
            for (i in 0 until 4) {
                LabeledSlider(tr(names[i]), q[i].coerceAtMost(maxC), 0f..maxC.coerceAtLeast(1f), "${q[i].roundToInt()}") { v ->
                    state.updateNode(n.id, "c4_$i") {
                        val b = it.radii()
                        val a = floatArrayOf(b[0], b[1], b[2], b[3]); a[i] = v
                        it.copy(cTL = a[0], cTR = a[1], cBR = a[2], cBL = a[3])
                    }
                }
            }
        }
        val pc = n.pressCorner
        LabeledSlider(tr("press_corner"), if (pc < 0f) n.corner.coerceAtMost(maxC) else pc.coerceAtMost(maxC), 0f..maxC.coerceAtLeast(1f),
            if (pc < 0f) tr("blur_off") else "${min(pc, maxC).roundToInt()}") { v ->
            state.updateNode(n.id, "presscorner") { it.copy(pressCorner = v) }
        }
        if (pc >= 0f) {
            TextButton(onClick = { state.updateNode(n.id) { it.copy(pressCorner = -1f) } }) { Text(tr("press_corner_off")) }
        }
    }
}

@Composable
fun ShapeControl(state: EditorState, n: Node) {
    Column {
        SectionTitle(tr("shape_morph"))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ShapeLibrary.all) { def ->
                val color = if (def.id == n.shapeId) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                Box(
                    Modifier.size(56.dp).clip(DsShape.card)
                        .background(if (def.id == n.shapeId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { state.setShape(def.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(34.dp)) { drawPath(def.cubics.appendTo(Path(), 0f, 0f, size.width, size.height), color) }
                }
            }
        }
    }
}

/** Рамка текста: фиксировать ширину и высоту, выравнивание внутри рамки. */
@Composable
fun TextBoxControl(state: EditorState, n: Node) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle(tr("text_box"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = n.fixW, onClick = { state.updateNode(n.id) { it.copy(fixW = !it.fixW).withTextSize() } }, label = { Text(tr("text_fix_w")) })
            FilterChip(selected = n.fixH, onClick = { state.updateNode(n.id) { it.copy(fixH = !it.fixH).withTextSize() } }, label = { Text(tr("text_fix_h")) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((i, key) in listOf("text_left", "text_center", "text_right").withIndex()) {
                FilterChip(selected = n.textAlign == i, onClick = { state.updateNode(n.id) { it.copy(textAlign = i).withTextSize() } }, label = { Text(tr(key)) })
            }
        }
        if (n.fixH) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((i, key) in listOf("text_top", "text_middle", "text_bottom").withIndex()) {
                FilterChip(selected = n.textVAlign == i, onClick = { state.updateNode(n.id) { it.copy(textVAlign = i).withTextSize() } }, label = { Text(tr(key)) })
            }
        }
    }
}

@Composable
fun TextSizeControl(state: EditorState, n: Node) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle(tr("size_scale"))
        // токены зависят от размера листа: на большом листе те же стили крупнее (см. typeScaleFactor)
        val k = github.qwenz.vexel.data.typeScaleFactor(state.width, state.height)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TypeScale) { (label, size) ->
                val real = kotlin.math.round(size * k)
                FilterChip(
                    selected = if (n.textTok > 0f) n.textTok == size else n.fontSize == real,
                    onClick = { state.updateNode(n.id) { it.copy(fontSize = real, textTok = size).withTextSize() } },
                    label = { Text(label) },
                )
            }
        }
        LabeledSlider(tr("custom_size"), n.fontSize.coerceIn(6f, 160f), 6f..160f, "${n.fontSize.roundToInt()}") { v ->
            state.updateNode(n.id, "fs") { it.copy(fontSize = v.roundToInt().toFloat(), textTok = 0f).withTextSize() }
        }
    }
}

@Composable
fun WeightControl(state: EditorState, n: Node) {
    Column {
        SectionTitle(tr("weight"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Regular" to 400, "Medium" to 500, "Bold" to 700).forEach { (label, w) ->
                FilterChip(selected = n.weight == w, onClick = { setFont(state, n, null, w) }, label = { Text(label) })
            }
        }
    }
}

/** Выбор шрифта: системный или один из импортированных; кнопка добавляет свой .ttf/.otf. */
@Composable
fun FontPicker(state: EditorState, n: Node) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) { Fonts.import(uri) }
            if (name == null) Toast.makeText(context, tr("font_load_failed"), Toast.LENGTH_LONG).show()
            else state.updateNode(n.id) { it.copy(font = name).withTextSize() }
        }
    }
    Column {
        SectionTitle(tr("font"))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(selected = n.font.isEmpty(), onClick = { state.updateNode(n.id) { it.copy(font = "").withTextSize() } },
                    label = { Text(tr("system_font")) })
            }
            items(Fonts.builtinFonts) { f ->
                FilterChip(selected = n.font == f, onClick = { state.updateNode(n.id) { it.copy(font = f).withTextSize() } },
                    label = { Text(Fonts.displayName(f)) })
            }
            items(Fonts.names.toList()) { f ->
                FilterChip(selected = n.font == f, onClick = { state.updateNode(n.id) { it.copy(font = f).withTextSize() } },
                    label = { Text(Fonts.displayName(f)) })
            }
            item {
                FilterChip(selected = false, onClick = { picker.launch("*/*") }, label = { Text(tr("add_font")) })
            }
        }
    }
}

private fun setFont(state: EditorState, n: Node, size: Float?, weight: Int?) {
    state.updateNode(n.id) { it.copy(fontSize = size ?: it.fontSize, textTok = if (size != null) 0f else it.textTok, weight = weight ?: it.weight).withTextSize() }
}

/** Смена ширины/высоты из полей: центр остаётся на месте; при включённых пропорциях - второй размер подстраивается. */
internal fun resizeTo(state: EditorState, n: Node, w: Float?, h: Float?) {
    state.updateNode(n.id) { o ->
        var nw = w ?: o.w; var nh = h ?: o.h
        if (o.ratioLock) { if (w != null) nh = o.h * nw / o.w else nw = o.w * nh / o.h }
        nw = nw.coerceAtLeast(1f); nh = nh.coerceAtLeast(1f)
        o.withScaledCorners(nw, nh).copy(x = o.cx - nw / 2f, y = o.cy - nh / 2f, w = nw, h = nh)
    }
}

@Composable
fun LabeledSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, shown: String, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(shown, style = MaterialTheme.typography.labelLarge)
        }
        Slider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range)
    }
}

// =============================================================== тон проекта

val SeedPresets = listOf(
    0xFF6750A4, 0xFF0B57D0, 0xFF006A6A, 0xFF2E7D32, 0xFF7C5800, 0xFFB3261E, 0xFFAD1457, 0xFF4E5B92,
).map { it.toInt() }

/** Схема цветов с обоев (Material You). Требует Android 12+. */
fun dynamicTone(context: Context, dark: Boolean): Tone {
    val cs = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    val colors = listOf(
        cs.primary, cs.onPrimary, cs.primaryContainer, cs.onPrimaryContainer,
        cs.secondary, cs.secondaryContainer, cs.onSecondaryContainer,
        cs.tertiary, cs.tertiaryContainer, cs.onTertiaryContainer,
        cs.error, cs.errorContainer,
        cs.surface, cs.surfaceContainerLow, cs.surfaceContainer, cs.surfaceContainerHigh, cs.surfaceContainerHighest,
        cs.onSurface, cs.onSurfaceVariant, cs.outline, cs.outlineVariant, cs.inverseSurface,
    ).map { it.toArgb() }
    return Tone(Tone.MODE_DYNAMIC, cs.primary.toArgb(), dark, colors)
}

/** Тон проекта: базовая схема, схема от выбранного цвета или от обоев. Все слои с токенами перекрашиваются сразу. */
@Composable
fun ToneSection(state: EditorState, header: Boolean = true) {
    val context = LocalContext.current
    val tone = state.tone
    val canDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var picker by remember { mutableStateOf(false) }
    fun rebuild(mode: Int, dark: Boolean, seed: Int = tone.seed) {
        state.applyTone(
            when {
                mode == Tone.MODE_DYNAMIC && canDynamic -> dynamicTone(context, dark)
                mode == Tone.MODE_SEED || mode == Tone.MODE_DYNAMIC -> Tone.fromSeed(seed, dark)
                mode == Tone.MODE_IOS -> Tone.ios(dark)
                else -> Tone.baseline(dark)
            },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (header) Text(tr("project_tone"), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tone.mode == Tone.MODE_IOS) FilterChip(selected = true, onClick = {}, label = { Text("iOS") })
            FilterChip(selected = tone.mode == Tone.MODE_BASELINE, onClick = { rebuild(Tone.MODE_BASELINE, tone.dark) }, label = { Text(tr("tone_base")) })
            FilterChip(selected = tone.mode == Tone.MODE_SEED, onClick = { rebuild(Tone.MODE_SEED, tone.dark) }, label = { Text(tr("custom_color")) })
            FilterChip(selected = tone.mode == Tone.MODE_DYNAMIC, enabled = canDynamic,
                onClick = { rebuild(Tone.MODE_DYNAMIC, tone.dark) }, label = { Text(tr("tone_wallpaper")) })
        }
        if (tone.mode == Tone.MODE_SEED) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                item {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { picker = true },
                        contentAlignment = Alignment.Center,
                    ) { QIcon(Ico.Fill, size = 22.dp, tint = MaterialTheme.colorScheme.primary) }
                }
                items(SeedPresets) { c ->
                    val selected = (tone.seed or 0xFF000000.toInt()) == c
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(Color(c))
                            .border(if (selected) 3.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .clickable { rebuild(Tone.MODE_SEED, tone.dark, c) },
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("dark_scheme"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            github.qwenz.vexel.ui.common.VexelSwitch(tone.dark, { rebuild(tone.mode, it) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (t in intArrayOf(Tok.PRIMARY, Tok.PRIMARY_CONTAINER, Tok.SECONDARY_CONTAINER, Tok.TERTIARY, Tok.SURFACE, Tok.SURFACE_HIGHEST, Tok.ON_SURFACE)) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(Color(tone.color(t)))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                )
            }
        }
    }
    if (picker) ColorPickerDialog(tone.seed, onDismiss = { picker = false }, onConfirm = { rebuild(Tone.MODE_SEED, tone.dark, it); picker = false })
}

// =============================================================== холст

private val CanvasPresets get() = listOf(
    Triple(tr("preset_phone"), 360f, 800f), Triple(tr("preset_compact"), 360f, 640f), Triple(tr("preset_tablet"), 834f, 1194f),
    Triple(tr("preset_square"), 512f, 512f), Triple(tr("preset_desktop"), 1280f, 800f),
)

@Composable
internal fun CanvasSettings(state: EditorState, tone: Boolean = true, header: Boolean = true) {
    val bgContext = LocalContext.current
    val bgScope = rememberCoroutineScope()
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) bgScope.launch {
            val img = withContext(Dispatchers.IO) { Assets.importImage(uri) }
            if (img == null) Toast.makeText(bgContext, tr("image_open_failed"), Toast.LENGTH_SHORT).show()
            else insertSheetImage(state, img)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (tone) ToneSection(state)
        if (header) Text(tr("canvas"), style = MaterialTheme.typography.titleMedium)
        SectionTitle(tr("size_dp"))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CanvasPresets) { (label, w, h) ->
                FilterChip(
                    selected = state.width == w && state.height == h,
                    onClick = { state.setCanvasSize(w, h); state.fitted = false },
                    label = { Text("$label ${w.roundToInt()}x${h.roundToInt()}") },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(tr("width"), state.width, { state.setCanvasSize(it, state.height) }, Modifier.weight(1f))
            NumberField(tr("height"), state.height, { state.setCanvasSize(state.width, it) }, Modifier.weight(1f))
        }
        ColorRow(tr("sheet_background"), state.background, state.tone, state.bgToken) { c, t -> state.updateBackground(c, t) }
        github.qwenz.vexel.ui.common.OutlinedButton(onClick = { bgPicker.launch("image/*") }) { Text(tr("sheet_bg_image")) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("glass_project"), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(8.dp)); github.qwenz.vexel.ui.common.BetaBadge()
        }
        Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((m, key) in listOf(-1 to "glass_follow", 0 to "liquid_auto", 1 to "liquid_shader", 2 to "liquid_simple", 3 to "glass_blur_only")) {
                FilterChip(selected = state.glassMode == m, onClick = { state.updateGlassMode(m) }, label = { Text(tr(key)) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            QIcon(Ico.Grid); Spacer(Modifier.width(12.dp))
            Text(tr("grid_8"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            github.qwenz.vexel.ui.common.VexelSwitch(state.showGrid, { state.showGrid = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            QIcon(Ico.Guides); Spacer(Modifier.width(12.dp))
            Text(tr("smart_guides"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            github.qwenz.vexel.ui.common.VexelSwitch(state.smartGuides, { state.smartGuides = it })
        }
        if (state.smartGuides) {
            SnapRow("snap_sheet_edges", state.snapSheetEdges) { state.snapSheetEdges = it }
            SnapRow("snap_sheet_center", state.snapSheetCenter) { state.snapSheetCenter = it }
            SnapRow("snap_obj_edges", state.snapObjEdges) { state.snapObjEdges = it }
            SnapRow("snap_obj_centers", state.snapObjCenters) { state.snapObjCenters = it }
        }
    }
}

@Composable
private fun SnapRow(key: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.padding(start = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(key), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        github.qwenz.vexel.ui.common.VexelSwitch(value, onChange)
    }
}
