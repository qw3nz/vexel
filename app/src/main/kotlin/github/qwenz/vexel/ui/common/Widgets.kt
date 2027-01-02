package github.qwenz.vexel.ui.common

import github.qwenz.vexel.ui.theme.DsShape
import github.qwenz.vexel.i18n.tr

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.DesignPalette
import github.qwenz.vexel.data.Tone
import github.qwenz.vexel.ui.theme.Motion
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Иконка-кнопка с 'живой' формой: круг -> скруглённый квадрат при выборе, ещё круче при нажатии. */
@Composable
fun QIconButton(
    ico: Ico,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    tonal: Boolean = false,
    plain: Boolean = false,
    size: Dp = 48.dp,
    fill: Float = -1f,
) {
    if (UiStyle.glasmioOn) {
        val tint = io.github.neoruaa.glasmio.core.GlasmioTheme.colors.content
        val icon = if (selected) Color.White else tint
        io.github.neoruaa.glasmio.ui.GlasmioIconButton(
            onClick = onClick, enabled = enabled, size = size,
            emphasis = if (selected) io.github.neoruaa.glasmio.glass.GlassEmphasis.Prominent else io.github.neoruaa.glasmio.glass.GlassEmphasis.Regular,
            modifier = modifier.semantics { if (label != null) contentDescription = label },
        ) { QIcon(ico, tint = if (enabled) icon else icon.copy(alpha = 0.38f), fill = fill, size = if (size < 40.dp) 20.dp else 24.dp) }
        return
    }
    if (UiStyle.modern) {
        // Material 3 Expressive: визуальная кнопка-значок 40dp со значком 24dp, цель касания 48dp, state layer - родная волна.
        // Выбранная (toggle) - primary/onPrimary, тональная - secondaryContainer/onSecondaryContainer, обычная - без заливки.
        val scheme = MaterialTheme.colorScheme
        val source = remember { MutableInteractionSource() }
        val container by animateColorAsState(
            when { selected -> scheme.primary; tonal -> scheme.secondaryContainer; else -> Color.Transparent },
            animationSpec = Motion.effects(), label = "m3IconContainer",
        )
        val content = when { selected -> scheme.onPrimary; tonal -> scheme.onSecondaryContainer; else -> scheme.onSurfaceVariant }
        Box(modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(container)
                    .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
                    .semantics { if (label != null) contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                QIcon(ico, tint = if (enabled) content else content.copy(alpha = 0.38f), fill = fill, size = 24.dp)
            }
        }
        return
    }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val modern = UiStyle.modern
    val corner by animateDpAsState(
        // Material 3: значок-кнопка всегда круглая (без перетекания формы при нажатии/выборе); Vexel - прежняя «живая» форма
        targetValue = if (UiStyle.ios || modern) size / 2 else if (pressed) 10.dp else if (selected) 16.dp else size / 2,
        animationSpec = Motion.spatial(), label = "corner",
    )
    // iOS: без волны; под пальцем кнопка растёт и подсвечивается, при отпускании пружинит
    val iosPress by animateFloatAsState(
        if (UiStyle.ios && pressed) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 420f), label = "iosPress",
    )
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        when {
            selected -> if (UiStyle.ios) scheme.onSurface.copy(alpha = 0.14f) else scheme.secondaryContainer
            plain -> Color.Transparent
            // Material 3: тональная кнопка-значок - secondaryContainer, обычная - без заливки
            tonal || UiStyle.ios -> if (modern) scheme.secondaryContainer else scheme.surfaceContainerHighest.copy(alpha = if (UiStyle.ios) 0.75f else 1f)
            else -> Color.Transparent
        }, label = "container",
    )
    val content = when {
        selected -> if (UiStyle.ios) scheme.primary else scheme.onSecondaryContainer
        UiStyle.ios -> scheme.onSurface
        tonal && modern -> scheme.onSecondaryContainer
        else -> scheme.onSurfaceVariant
    }
    Box(
        modifier
            // Material 3: цель касания не меньше 48dp даже у маленькой кнопки-значка
            .size(if (modern && size < 48.dp) 48.dp else size)
            .graphicsLayer { val k = 1f + 0.12f * iosPress.coerceIn(0f, 1.5f); scaleX = k; scaleY = k }
            .clip(if (modern) CircleShape else TikTok.shape(ico, RoundedCornerShape(corner)))
            .background(container)
            .iceCaps()
            .drawBehind { if (iosPress > 0.01f) drawRect(Color.White.copy(alpha = 0.16f * iosPress.coerceIn(0f, 1f))) }
            .clickable(
                interactionSource = source, indication = if (UiStyle.ios) null else LocalIndication.current,
                enabled = enabled, role = Role.Button, onClick = onClick,
            )
            .semantics { if (label != null) contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        // Material 3: значок всегда 24dp (20dp у совсем маленьких кнопок), а не во всю кнопку
        QIcon(ico, tint = if (enabled) content else content.copy(alpha = 0.38f), fill = fill, size = if (modern) (if (size < 40.dp) 20.dp else 24.dp) else 24.dp)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.padding(top = 4.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun fmt(v: Float): String =
    if (abs(v - v.roundToInt()) < 0.005f) v.roundToInt().toString() else String.format(Locale.US, "%.1f", v)

/** Числовое поле: значение применяется по 'Готово' или при потере фокуса. */
@Composable
fun NumberField(label: String, value: Float, onCommit: (Float) -> Unit, modifier: Modifier = Modifier) {
    var text by remember(value) { mutableStateOf(fmt(value)) }
    val focus = LocalFocusManager.current
    fun commit() {
        val v = text.replace(',', '.').toFloatOrNull()
        if (v != null && abs(v - value) > 0.001f) onCommit(v) else text = fmt(value)
    }
    OutlinedTextField(
        value = text, onValueChange = { text = it },
        label = { Text(label) }, singleLine = true,
        modifier = modifier.onFocusChanged { if (!it.isFocused) commit() },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { commit(); focus.clearFocus() }),
        shape = DsShape.field,
        textStyle = MaterialTheme.typography.bodyMedium,
    )
}

/**
 * Ряд цветов тона проекта + нейтральные + 'свой цвет'.
 * Цвет из тона выдаётся с токеном (слой будет следовать тону), остальные - с token = -1.
 */
@Composable
fun ColorRow(
    title: String, color: Int, tone: Tone, token: Int = -1, modifier: Modifier = Modifier,
    onEyedropper: (() -> Unit)? = null,
    onPick: (argb: Int, token: Int) -> Unit,
) {
    var picker by remember { mutableStateOf(false) }
    val outline = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    Column(modifier) {
        SectionTitle(title)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            item { ColorSwatch(0, false, tr("custom_color"), { picker = true }) { QIcon(Ico.Fill, size = 20.dp, tint = primary) } }
            if (onEyedropper != null) item {
                ColorSwatch(0, false, tr("eyedropper"), onEyedropper) { QIcon(Ico.Pipette, size = 20.dp, tint = primary) }
            }
            itemsIndexed(DesignPalette.baseline) { i, sw ->
                val argb = tone.color(i, sw.argb)
                ColorSwatch(argb, token == i, sw.name, { onPick(argb, i) })
            }
            items(DesignPalette.neutral) { s ->
                ColorSwatch(s.argb, token < 0 && s.argb == color, s.name, { onPick(s.argb, -1) })
            }
        }
    }
    if (picker) ColorPickerDialog(color, onDismiss = { picker = false }, onConfirm = { onPick(it, -1); picker = false })
}

/** Кружок цвета с областью нажатия 48 dp (сам кружок 36 dp). */
@Composable
private fun ColorSwatch(argb: Int, selected: Boolean, name: String, onClick: () -> Unit, content: (@Composable () -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick).semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape)
                .background(if (argb == 0) Color.Transparent else Color(argb))
                .border(BorderStroke(if (selected) 3.dp else 1.dp, if (selected) scheme.primary else scheme.outline), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (content != null) content()
            else if (argb == 0) Canvas(Modifier.size(36.dp)) {
                drawLine(scheme.error, Offset(size.width * 0.22f, size.height * 0.78f), Offset(size.width * 0.78f, size.height * 0.22f), 4f)
            }
        }
    }
}

private fun hexOf(argb: Int): String = String.format(Locale.US, "%08X", argb)

@Composable
fun ColorPickerDialog(initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val init = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var hue by remember { mutableFloatStateOf(init[0]) }
    var sat by remember { mutableFloatStateOf(init[1]) }
    var value by remember { mutableFloatStateOf(init[2]) }
    var alpha by remember { mutableFloatStateOf(if (initial == 0) 1f else (initial ushr 24) / 255f) }
    val argb = android.graphics.Color.HSVToColor((alpha * 255).roundToInt(), floatArrayOf(hue, sat, value))
    var hexText by remember { mutableStateOf(hexOf(argb)) }
    LaunchedEffect(argb) { hexText = hexOf(argb) }
    val hueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("color")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Canvas(
                    Modifier.fillMaxWidth().height(180.dp).clip(DsShape.tile)
                        .pointerInput(Unit) {
                            detectTapGestures { p ->
                                sat = (p.x / size.width).coerceIn(0f, 1f); value = 1f - (p.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(onDragStart = { p ->
                                sat = (p.x / size.width).coerceIn(0f, 1f); value = 1f - (p.y / size.height).coerceIn(0f, 1f)
                            }) { change, _ ->
                                sat = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                            }
                        },
                ) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, hueColor)))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val c = Offset(sat * size.width, (1f - value) * size.height)
                    drawCircle(Color.White, 14f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(4f))
                    drawCircle(Color.Black, 16f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
                }
                Text(tr("tone"), style = MaterialTheme.typography.labelMedium)
                Canvas(
                    Modifier.fillMaxWidth().height(28.dp).clip(adaptiveShape(14.dp))
                        .pointerInput(Unit) { detectTapGestures { p -> hue = (p.x / size.width).coerceIn(0f, 1f) * 360f } }
                        .pointerInput(Unit) { detectDragGestures { change, _ -> hue = (change.position.x / size.width).coerceIn(0f, 1f) * 360f } },
                ) {
                    drawRect(Brush.horizontalGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                    val x = hue / 360f * size.width
                    drawCircle(Color.White, 12f, Offset(x, size.height / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(4f))
                    drawCircle(Color.Black, 14f, Offset(x, size.height / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
                }
                Text(tr("opacity"), style = MaterialTheme.typography.labelMedium)
                Slider(alpha, { alpha = it }, valueRange = 0f..1f)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Color(argb)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    OutlinedTextField(
                        value = hexText, onValueChange = { t ->
                            hexText = t.uppercase().filter { it in "0123456789ABCDEF" }.take(8)
                            val parsed = when (hexText.length) {
                                6 -> hexText.toLongOrNull(16)?.let { (0xFF000000 or it).toInt() }
                                8 -> hexText.toLongOrNull(16)?.toInt()
                                else -> null
                            }
                            if (parsed != null) {
                                val hsv = FloatArray(3); android.graphics.Color.colorToHSV(parsed, hsv)
                                hue = hsv[0]; sat = hsv[1]; value = hsv[2]; alpha = (parsed ushr 24) / 255f
                            }
                        },
                        label = { Text("HEX (AARRGGBB)") }, singleLine = true, shape = DsShape.field,
                        modifier = Modifier.weightFill(),
                    )
                }
            }
        },
        confirmButton = { TextButton({ onConfirm(argb) }) { Text(tr("done")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("cancel")) } },
    )
}

private fun Modifier.weightFill(): Modifier = this.width(190.dp)

/** Раздел панели, который можно свернуть: заголовок со стрелкой, состояние помнится, пока открыто приложение. */
@androidx.compose.runtime.Composable
fun PanelSection(title: String, initiallyOpen: Boolean = true, content: @androidx.compose.runtime.Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(initiallyOpen) }
    val m3 = UiStyle.modern
    val scheme = MaterialTheme.colorScheme
    val card = !UiStyle.ios
    // стрелка плавно поворачивается вместо подмены иконки
    val arrow by animateFloatAsState(if (open) 0f else -90f, Motion.spatial(), label = "secArrow")
    // Material 3: раздел - карточка filled (surfaceContainerHighest, corner large), заголовок - titleSmall по onSurface
    androidx.compose.foundation.layout.Column(
        if (card) Modifier.fillMaxWidth().clip(if (m3) MaterialTheme.shapes.large else DsShape.card)
            .background(if (m3) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 4.dp)
        else Modifier.padding(horizontal = 4.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(if (open) 8.dp else 0.dp),
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clip(DsShape.control)
                .clickable(role = Role.Button) { open = !open }
                .padding(horizontal = if (card) 0.dp else 4.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(
                title, Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = if (m3) scheme.onSurface else scheme.primary,
            )
            QIcon(Ico.ChevronDown, Modifier.rotate(arrow), tint = scheme.onSurfaceVariant, size = 22.dp)
        }
        if (open) {
            content()
            if (card) androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
        }
    }
}
