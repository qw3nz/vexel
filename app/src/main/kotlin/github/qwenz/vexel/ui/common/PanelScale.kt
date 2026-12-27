package github.qwenz.vexel.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Размер нижних панелей редактора (настройка "Размер панелей"): всё внутри (текст, отступы, кнопки) уменьшается или растёт вместе. */
@Composable
fun PanelScale(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    val f = UiStyle.panelScale
    if (kotlin.math.abs(f - 1f) < 0.01f) content()
    else CompositionLocalProvider(LocalDensity provides Density(d.density * f, d.fontScale)) { content() }
}
