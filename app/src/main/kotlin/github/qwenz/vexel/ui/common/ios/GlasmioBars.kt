package github.qwenz.vexel.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.neoruaa.glasmio.ui.GlasmioTabItem

/** Нижняя панель iOS 26: стеклянные вкладки и отдельная круглая кнопка поиска (ключ 3), всё из Glasmio. */
@Composable
fun GlasmioTabBarHost(selected: Int, onSelect: (Int) -> Unit, labels: List<String>, searchLabel: String, modifier: Modifier = Modifier) {
    val items = remember(labels) {
        listOf(
            GlasmioTabItem(0, labels[0], SfSymbol.HouseFilled),
            GlasmioTabItem(1, labels[1], SfSymbol.SquareStackFilled),
            GlasmioTabItem(2, labels[2], SfSymbol.Gearshape),
        )
    }
    val search = remember(searchLabel) { GlasmioTabItem(3, searchLabel, SfSymbol.Search) }
    val compact = remember { mutableFloatStateOf(0f) }
    GlasmioNavigationBarWithTrailingItem(
        items = items,
        trailingItem = search,
        selectedKey = selected,
        onSelected = onSelect,
        onExpand = {},
        compactProgress = compact,
        compactSize = 56.dp,
        modifier = modifier.fillMaxWidth(),
    )
}
