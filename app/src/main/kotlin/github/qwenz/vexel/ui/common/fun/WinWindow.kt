package github.qwenz.vexel.ui.common

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/**
 * Режим 'Windows 11' для всего приложения: каждый диалог превращается в настоящее окно Windows - заголовок с иконкой,
 * кнопки свернуть/развернуть/закрыть (закрыть всегда красная, как в моде для тиктока), окно можно таскать за заголовок.
 */
object WinMode {
    var on by mutableStateOf(false)
    /** Подрежим «Windows XP»: обои Bliss, синяя панель задач, окна с синим заголовком. */
    var xp by mutableStateOf(false)
}

/**
 * Окно Windows 11. Тащится за заголовок, двойной тап по заголовку (или средняя кнопка) разворачивает на весь экран,
 * левая кнопка сворачивает до одного заголовка. [flash] - счётчик: при каждом увеличении заголовок мигает (как у модальных окон).
 */
@Composable
fun WinFrame(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    flash: Int = 0,
    maxHeight: Dp = 520.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = isDarkUi()
    val xp = WinMode.xp
    val bg = if (xp) Color(0xFFECE9D8) else if (dark) Color(0xFF202020) else Color(0xFFF3F3F3)
    val fg = if (xp) Color(0xFF1A1A1A) else if (dark) Color.White else Color(0xFF1A1A1A)
    val bar = if (dark) Color(0xFF2B2B2B) else Color(0xFFE9E9E9)
    var off by remember { mutableStateOf(Offset.Zero) }
    var mini by remember { mutableStateOf(false) }
    var maxi by remember { mutableStateOf(false) }
    val flashAnim = remember { Animatable(0f) }
    LaunchedEffect(flash) {
        if (flash > 0) repeat(3) {
            flashAnim.animateTo(1f, tween(70))
            flashAnim.animateTo(0f, tween(70))
        }
    }
    val shape = RoundedCornerShape(8.dp)
    CompositionLocalProvider(LocalContentColor provides fg) {
        Column(
            (if (maxi) Modifier.fillMaxSize() else modifier)
                .offset { if (maxi) IntOffset.Zero else IntOffset(off.x.roundToInt(), off.y.roundToInt()) }
                .shadow(20.dp, shape)
                .clip(shape)
                .background(bg)
                .border(if (xp) 3.dp else 1.dp, if (xp) Color(0xFF0A5AE8) else fg.copy(alpha = 0.18f), shape)
                .pointerInput(Unit) { detectTapGestures { } }
                .animateContentSize(),
        ) {
            Row(
                Modifier.fillMaxWidth().height(40.dp)
                    .then(if (xp) Modifier.background(Brush.verticalGradient(listOf(Color(0xFF0A5AE8), Color(0xFF3D8DF5), Color(0xFF0A5AE8)))) else Modifier.background(lerp(bar, Color(0xFF0A84FF), flashAnim.value * 0.55f)))
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            if (!maxi) off = off + drag
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { maxi = !maxi; mini = false }) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(12.dp))
                QwelLogo(Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = if (xp) Color.White else fg, fontWeight = if (xp) FontWeight.Bold else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
                CaptionButton(0, fg, xp) { mini = !mini; maxi = false }
                CaptionButton(1, fg, xp) { maxi = !maxi; mini = false }
                CaptionButton(2, fg, xp, onClose)
            }
            if (!mini) Column(
                (if (maxi) Modifier.weight(1f) else Modifier.heightIn(max = maxHeight)).verticalScroll(rememberScrollState()),
                content = content,
            )
        }
    }
}

/** Кнопка заголовка: 0 - свернуть, 1 - развернуть, 2 - закрыть (красная всегда). */
@Composable
private fun CaptionButton(kind: Int, fg: Color, xp: Boolean, onClick: () -> Unit) {
    val red = kind == 2
    if (xp) {
        Box(Modifier.width(32.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(3.dp)).background(if (red) Color(0xFFE0543A) else Color(0xFF2F6FE6))
                    .border(1.dp, Color.White, RoundedCornerShape(3.dp)).clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(9.dp)) {
                    val sw = 1.6.dp.toPx()
                    when (kind) {
                        0 -> drawLine(Color.White, Offset(0f, size.height), Offset(size.width, size.height), sw)
                        1 -> drawRect(Color.White, style = Stroke(sw))
                        else -> {
                            drawLine(Color.White, Offset.Zero, Offset(size.width, size.height), sw)
                            drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height), sw)
                        }
                    }
                }
            }
        }
        return
    }
    Box(
        Modifier.width(46.dp).fillMaxHeight().background(if (red) Color(0xFFC42B1C) else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(10.dp)) {
            val c = if (red) Color.White else fg
            val sw = 1.2.dp.toPx()
            when (kind) {
                0 -> drawLine(c, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), sw)
                1 -> drawRect(c, style = Stroke(sw))
                else -> {
                    drawLine(c, Offset.Zero, Offset(size.width, size.height), sw)
                    drawLine(c, Offset(size.width, 0f), Offset(0f, size.height), sw)
                }
            }
        }
    }
}

/** Нижняя полоса окна с кнопками справа. */
@Composable
fun WinFooter(content: @Composable RowScope.() -> Unit) {
    val dark = isDarkUi()
    Row(
        Modifier.fillMaxWidth().background(if (dark) Color(0xFF1B1B1B) else Color(0xFFE5E5E5)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Прямоугольная кнопка окна: [primary] - залита акцентом. Внутрь кладут обычную TextButton. */
@Composable
fun WinButtonBox(primary: Boolean, content: @Composable () -> Unit) {
    val dark = isDarkUi()
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.defaultMinSize(minWidth = 88.dp).clip(RoundedCornerShape(4.dp))
            .background(if (primary) scheme.primary.copy(alpha = 0.22f) else if (dark) Color(0xFF3A3A3A) else Color.White),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Замена AlertDialog в режиме Windows 11: диалог - окно, которое можно двигать. Клик мимо окна мигает заголовком, как у модальных окон. */
@Composable
internal fun WinAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)?,
    icon: (@Composable () -> Unit)?,
    title: (@Composable () -> Unit)?,
    text: (@Composable () -> Unit)?,
) {
    var flash by remember { mutableIntStateOf(0) }
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { flash++ } }
                .statusBarsPadding().navigationBarsPadding().padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            WinFrame("Vexel", onDismissRequest, Modifier.widthIn(max = 420.dp).fillMaxWidth(), flash = flash) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (icon != null) { icon(); Spacer(Modifier.height(8.dp)) }
                    if (title != null) CompositionLocalProvider(
                        LocalTextStyle provides MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                    ) { title() }
                    if (text != null) {
                        Spacer(Modifier.height(10.dp))
                        CompositionLocalProvider(
                            LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center),
                        ) { text() }
                    }
                }
                WinFooter {
                    if (dismissButton != null) WinButtonBox(false) { dismissButton() }
                    WinButtonBox(true) { confirmButton() }
                }
            }
        }
    }
}
