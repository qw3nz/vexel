package github.qwenz.vexel.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/**
 * Нижняя навигация Material 3 - стандартный компонент по гайдлайнам: индикатор никуда не ездит,
 * у выбранной вкладки он раскрывается из центра значка, у прежней гаснет на месте.
 */
@Composable
fun MaterialNavBar(items: List<Pair<Ico, String>>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    NavigationBar(modifier) {
        items.forEachIndexed { i, item ->
            val on = i == selected
            // активный значок залит, неактивный - контурный
            val fill by animateFloatAsState(if (on) 1f else 0f, tween(200), label = "navFill")
            NavigationBarItem(
                selected = on,
                onClick = { onSelect(i) },
                icon = { QIcon(item.first, fill = fill) },
                label = { Text(item.second, maxLines = 1) },
            )
        }
    }
}
