package github.qwenz.vexel.ui.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.qwenz.vexel.ui.common.SymbolIcon
import github.qwenz.vexel.AppController
import github.qwenz.vexel.data.Project
import github.qwenz.vexel.i18n.tr
import github.qwenz.vexel.ui.common.GlassSearchField
import github.qwenz.vexel.ui.common.MorphingShape
import github.qwenz.vexel.ui.common.ProjectThumb
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.WithoutBackdrop
import github.qwenz.vexel.ui.common.adaptiveShape
import github.qwenz.vexel.ui.common.isDarkUi
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioListRow

// Главная в стиле Glasmio (как в его демо): крупный заголовок, карточка-«материал» с последним проектом,
// три действия и недавние проекты; внизу - стеклянные вкладки с отдельной кнопкой поиска (см. GlasmioTabBarHost).

private val PageSide = 20.dp

private class HomeAction(val symbol: String, val title: String, val onClick: () -> Unit)

@Composable
private fun pagePadding(): PaddingValues = PaddingValues(
    start = PageSide, end = PageSide,
    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 120.dp,
)

@Composable
private fun LargeTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title, modifier,
        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold),
        color = LocalGlassColors.current.content, maxLines = 1,
    )
}

@Composable
private fun Heading(text: String) {
    Text(
        text, Modifier.padding(start = 4.dp, top = 8.dp),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = LocalGlassColors.current.content,
    )
}

@Composable
internal fun GlasmioHome(
    controller: AppController,
    onNew: () -> Unit,
    onBlank: () -> Unit,
    onOpenFile: () -> Unit,
    onOpen: (Project) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalGlassColors.current
    val dark = isDarkUi()
    val recent = controller.projects.sortedByDescending { it.updated }.take(9)
    val last = recent.firstOrNull()
    // без проектов «Новый проект» - это сама большая карточка, второй раз он не нужен
    val actions = listOfNotNull(
        if (last != null) HomeAction("plus", tr("new_project"), onNew) else null,
        HomeAction("rectangle", tr("quick_blank"), onBlank),
        HomeAction("folder", tr("quick_open"), onOpenFile),
    )
    LazyColumn(modifier = modifier, contentPadding = pagePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "title") {
            Row(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                LargeTitle("Vexel", Modifier.weight(1f).padding(start = 4.dp))
                GlasmioIconButton(onClick = {
                    // AMOLED-режимы переключаются между собой, остальные - светлая/тёмная
                    controller.updateThemeMode(when (controller.themeMode) { 3 -> 4; 4 -> 3; else -> if (dark) 1 else 2 })
                }) { SymbolIcon(if (dark) "sun.max" else "moon", colors.content, size = 22.dp, description = tr("app_theme")) }
            }
        }
        item(key = "hero") {
            if (!controller.loaded) Box(Modifier.fillMaxWidth().height(212.dp), contentAlignment = Alignment.Center) { MorphingShape(Modifier.size(64.dp)) }
            else Hero(last, onOpen, onNew)
        }
        item(key = "actions") {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                actions.forEach { a ->
                    GlasmioCard(Modifier.weight(1f).fillMaxHeight().heightIn(min = 104.dp), onClick = a.onClick) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SymbolIcon(a.symbol, colors.accent, size = 25.dp)
                            Text(a.title, style = MaterialTheme.typography.titleSmall, color = colors.content, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (recent.size > 1) {
            item(key = "recent-heading") { Heading(tr("continue_work")) }
            item(key = "recent") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent.drop(1), key = { it.id }) { p ->
                        GlasmioCard(Modifier.width(132.dp), onClick = { onOpen(p) }) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.size(116.dp)) { ProjectThumb(p, inset = 6.dp, persist = true) }
                                Text(p.name, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelLarge, color = colors.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Последний проект крупно и стеклянная плашка с его названием поверх. */
@Composable
private fun Hero(p: Project?, onOpen: (Project) -> Unit, onNew: () -> Unit) {
    val colors = LocalGlassColors.current
    val open: () -> Unit = { if (p != null) onOpen(p) else onNew() }
    val backdrop = MaterialTheme.colorScheme.surfaceContainerHigh
    GlasmioBackdropHost(
        modifier = Modifier.fillMaxWidth().height(260.dp).clip(adaptiveShape(28.dp)),
        sampledContent = {
            // превью стоит над плашкой с названием, чтобы она не закрывала низ проекта
            Box(Modifier.fillMaxSize().background(backdrop)) {
                if (p != null) ProjectThumb(p, inset = 12.dp, modifier = Modifier.fillMaxSize().padding(bottom = 70.dp), persist = true)
            }
        },
        overlayContent = {
            GlassSurface(
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth(),
                material = NavigationGlassMaterial.RegularMedium,
                shape = adaptiveShape(20.dp),
                onClick = open,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(p?.name ?: tr("new_project"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    SymbolIcon("chevron.right", colors.content, size = 20.dp)
                }
            }
        },
    )
}

/** Отдельная вкладка поиска (круглая кнопка у стеклянной панели): поле и список проектов. */
@Composable
internal fun GlasmioSearchTab(controller: AppController, onOpen: (Project) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalGlassColors.current
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim()
    val found = controller.projects.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }.sortedByDescending { it.updated }
    LazyColumn(modifier = modifier, contentPadding = pagePadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item(key = "title") { LargeTitle(tr("search_tab"), Modifier.padding(top = 28.dp, start = 4.dp)) }
        item(key = "field") {
            WithoutBackdrop { GlassSearchField(query, { query = it }, tr("search_projects"), Modifier.fillMaxWidth(), clearLabel = tr("clear")) }
        }
        if (found.isEmpty()) item(key = "empty") {
            Text(
                tr(if (controller.projects.isEmpty()) "no_projects_hint" else "nothing_found"),
                Modifier.padding(horizontal = 4.dp, vertical = 24.dp),
                style = MaterialTheme.typography.bodyLarge, color = colors.secondaryContent,
            )
        } else item(key = "results") {
            GlasmioGroupedList(Modifier.fillMaxWidth()) {
                found.forEachIndexed { i, p ->
                    GlasmioListRow(
                        p.name,
                        leading = { Box(Modifier.padding(end = 12.dp).size(44.dp).clip(adaptiveShape(10.dp)).background(colors.groupedBackground)) { ProjectThumb(p, inset = 3.dp, persist = true) } },
                        onClick = { onOpen(p) },
                        showTopSeparator = i > 0,
                        showDisclosure = true,
                    )
                }
            }
        }
    }
}
