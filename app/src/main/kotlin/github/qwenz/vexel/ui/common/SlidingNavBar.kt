package github.qwenz.vexel.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Нижняя навигация Material 3 с одной общей пилюлей: она едет от вкладки к вкладке и в пути чуть вытягивается.
 * Стандартный NavigationBar так не умеет: у каждого пункта своя подсветка, которая гаснет на одном и растёт на другом.
 */
@Composable
fun SlidingNavBar(items: List<Pair<Ico, String>>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val pos by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.75f, stiffness = 380f), label = "navPill")
    Surface(modifier.fillMaxWidth(), color = scheme.surfaceContainer) {
        BoxWithConstraints(Modifier.navigationBarsPadding().fillMaxWidth().height(80.dp)) {
            val itemWidth = maxWidth / items.size.coerceAtLeast(1)
            // 0 у вкладки, 1 на полпути между соседними
            val travel = abs(pos - pos.roundToInt()) * 2f
            val pillWidth = 64.dp + 28.dp * travel
            Box(
                Modifier.offset(x = itemWidth * pos + (itemWidth - pillWidth) / 2, y = 12.dp)
                    .size(pillWidth, 32.dp).clip(CircleShape).background(scheme.secondaryContainer),
            )
            Row(Modifier.fillMaxWidth()) {
                items.forEachIndexed { i, item ->
                    val on = i == selected
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    val press by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "navPress")
                    // активный значок залит, неактивный - контурный
                    val fill by animateFloatAsState(if (on) 1f else 0f, tween(260), label = "navFill")
                    Column(
                        Modifier.weight(1f).height(80.dp)
                            .selectable(selected = on, interactionSource = source, indication = null, role = Role.Tab, onClick = { onSelect(i) })
                            .padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(Modifier.height(32.dp).width(64.dp).graphicsLayer { scaleX = press; scaleY = press }, contentAlignment = Alignment.Center) {
                            QIcon(item.first, tint = if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant, fill = fill)
                        }
                        Text(item.second, style = MaterialTheme.typography.labelMedium, color = if (on) scheme.secondary else scheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
    }
}
