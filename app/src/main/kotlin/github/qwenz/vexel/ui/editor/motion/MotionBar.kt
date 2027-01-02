package github.qwenz.vexel.ui.editor

import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.GlassStyle
import github.qwenz.vexel.ui.common.GlassSurface
import github.qwenz.vexel.ui.common.Ico
import github.qwenz.vexel.ui.common.QIcon
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.TextButton
import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.common.iosEdgeFade

/** Кнопка-значок панели анимации: в Glasmio - его стеклянная кнопка, иначе значок с круглой областью нажатия. */
@Composable
internal fun BarIcon(
    ico: Ico,
    label: String,
    onClick: () -> Unit,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    // Glasmio и Material 3: общая кнопка-значок (в M3 - визуал 40dp, цель 48dp, значок 24dp, выбранная primary)
    if (github.qwenz.vexel.ui.common.UiStyle.glasmioOn || github.qwenz.vexel.ui.common.UiStyle.modern) {
        github.qwenz.vexel.ui.common.QIconButton(ico, onClick, label = label, enabled = enabled, selected = selected, size = 40.dp)
        return
    }
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { QIcon(ico, tint = if (enabled) tint else tint.copy(alpha = 0.38f), size = 22.dp) }
}

/**
 * Нижняя панель анимации. Два уровня: список слотов выбранного слоя и содержимое одного слота.
 * Движение всегда записывается в слот: сначала он создаётся пустым, потом заполняется.
 */
@Composable
fun MotionBar(state: EditorState, onVideo: () -> Unit) {
    var catalog by remember { mutableStateOf<String?>(null) }
    var durDialog by remember { mutableStateOf(false) }
    var screenPage by remember { mutableStateOf(false) }
    var tall by remember { mutableStateOf(false) }
    if (durDialog) DurationDialog(state) { durDialog = false }
    catalog?.let { cat -> TemplateCatalog(state, cat) { catalog = null } }

    val sel = state.selection
    LaunchedEffect(sel, state.motionGroup) {
        state.syncMotionTarget()
        // выбрали другой слой - открытый слот закрывается
        val slot = state.motionSlot()
        if (slot != null && sel.isNotEmpty() && slot.target != state.motionTarget) state.openSlot(null)
    }
    val slot = state.motionSlot()
    // высота содержимого постоянная: панель не прыгает между списком, слотом и записью; ручка сверху растягивает её на пол-экрана
    val bodyH = (LocalConfiguration.current.screenHeightDp * (if (tall) 0.56f else 0.29f)).dp

    // лист помещается в место над панелью, чтобы слой было видно и его можно было тащить; при выходе вид возвращается
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
    var panelTop by remember { mutableIntStateOf(0) }
    LaunchedEffect(panelTop, state.viewSize) {
        val d = density.density
        if (panelTop > 0) state.fit(topInset = statusTop + 60 * d, bottomInset = state.viewSize.height - panelTop + 56 * d, padding = 8 * d)
    }
    DisposableEffect(state) { onDispose { state.fitted = false } }

    GlassSurface(
        if (github.qwenz.vexel.ui.common.UiStyle.modern) MaterialTheme.shapes.extraLarge else RoundedCornerShape(28.dp),
        Modifier.fillMaxWidth().onGloballyPositioned { panelTop = it.boundsInRoot().top.roundToInt() }, GlassStyle.Panel,
        classicColor = MaterialTheme.colorScheme.surfaceContainerLow,
        classicElevation = if (github.qwenz.vexel.ui.common.UiStyle.modern) 3.dp else 6.dp,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().height(14.dp).clickable { tall = !tall }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 40.dp, height = 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BarIcon(
                    if (state.motionPlaying) Ico.Stop else Ico.Play,
                    if (state.motionPlaying) trOr("stop", "Стоп") else trOr("play_anim", "Проиграть"),
                    { if (state.motionPlaying) state.motionPlaying = false else state.playMotion() },
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(secText(state.motionTime.toInt()), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                TextButton(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 4.dp), onClick = { durDialog = true }) {
                    Text("/ ${secText(state.motion.durationMs)} ${tr("sec_short")}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                }
                Box(Modifier.weight(1f))
                BarIcon(
                    Ico.Loop, tr("motion_loop"), { state.setMotionLoop(!state.motion.loop) },
                    tint = if (state.motion.loop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = state.motion.loop,
                )
                BarIcon(Ico.Undo, tr("undo"), { state.undoMotion() }, enabled = state.motionCanUndo)
                BarIcon(Ico.Redo, tr("redo"), { state.redoMotion() }, enabled = state.motionCanRedo)
                BarIcon(Ico.Screens, trOr("motion_screen", "Экран и видео"), { screenPage = !screenPage }, selected = screenPage)
                BarIcon(Ico.Check, trOr("done", "Готово"), { state.closeMotion() })
            }
            TimeRuler(state)
            Column(
                Modifier.height(bodyH).iosEdgeFade(top = 0.dp, bottom = 0.dp, ramp = 10.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    screenPage -> ScreenSettings(state, onVideo) { catalog = "screens" }
                    slot == null -> SlotList(state) { catalog = it }
                    else -> SlotEditor(state, slot) { catalog = it }
                }
            }
        }
    }
}

/** Общая шкала времени: тянуть - перемотка; подсвечен отрезок открытого слота. */
@Composable
private fun TimeRuler(state: EditorState) {
    val dur = state.motion.durationMs.coerceAtLeast(1)
    val c = MaterialTheme.colorScheme
    val slot = state.motionSlot()
    val jump = state.currentJump()
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(28.dp).clip(adaptiveShape(8.dp)).background(c.surfaceContainerHigh)
            .pointerInput(dur) {
                detectTapGestures { o -> state.motionPlaying = false; state.motionSeek(o.x / size.width * dur) }
            }
            .pointerInput(dur) {
                detectDragGestures { ch, _ -> ch.consume(); state.motionPlaying = false; state.motionSeek(ch.position.x.coerceIn(0f, size.width.toFloat()) / size.width * dur) }
            },
    ) {
        Canvas(Modifier.fillMaxWidth().height(28.dp)) {
            val k = size.width / dur
            if (slot != null) drawRect(c.primary.copy(alpha = 0.22f), Offset(slot.start * k, 0f), Size(slot.len * k, size.height))
            val step = if (dur <= 4000) 250 else if (dur <= 10000) 500 else 1000
            var t = 0
            while (t <= dur) {
                val h = if (t % 1000 == 0) 9.dp.toPx() else 5.dp.toPx()
                drawLine(c.outline, Offset(t * k, size.height - h), Offset(t * k, size.height), 1.dp.toPx())
                t += step
            }
            if (jump != null) drawCircle(c.tertiary, 4.dp.toPx(), Offset(jump.t * k, 6.dp.toPx()))
            drawLine(c.error, Offset(state.motionTime * k, 0f), Offset(state.motionTime * k, size.height), 2.dp.toPx())
        }
        val seconds = dur / 1000
        val every = if (seconds > 12) 5 else 1
        for (s in 0..seconds step every) {
            Text(
                "$s", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                modifier = Modifier.offset(x = (maxWidth * (s * 1000f / dur) + 3.dp).coerceAtMost(maxWidth - 14.dp), y = 2.dp),
            )
        }
    }
}
