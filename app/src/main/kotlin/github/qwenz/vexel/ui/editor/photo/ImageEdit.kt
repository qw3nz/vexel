package github.qwenz.vexel.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.data.Node
import github.qwenz.vexel.data.NodeKind
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.render.ImageAdjust
import github.qwenz.vexel.ui.common.Button
import github.qwenz.vexel.ui.common.FilterChip
import github.qwenz.vexel.ui.common.SectionTitle
import github.qwenz.vexel.ui.common.Text
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Слой с новыми границами обрезки; размер подгоняется, чтобы оставшаяся часть не растягивалась и не сдвигалась. */
private fun Node.withCrop(l: Float, t: Float, r: Float, b: Float): Node {
    val fw0 = 1f - cropL - cropR; val fh0 = 1f - cropT - cropB
    val fw1 = 1f - l - r; val fh1 = 1f - t - b
    if (fw0 < 0.05f || fh0 < 0.05f || fw1 < 0.1f || fh1 < 0.1f) return this
    val nw = w * fw1 / fw0; val nh = h * fh1 / fh0
    val lx = ((l - cropL) - (r - cropR)) / 2f * (w / fw0)
    val ly = ((t - cropT) - (b - cropB)) / 2f * (h / fh0)
    val a = rotation * PI.toFloat() / 180f
    val ncx = cx + lx * cos(a) - ly * sin(a)
    val ncy = cy + lx * sin(a) + ly * cos(a)
    return copy(cropL = l, cropT = t, cropR = r, cropB = b, w = nw, h = nh, x = ncx - nw / 2f, y = ncy - nh / 2f)
}

private fun Node.withoutCrop(): Node = withCrop(0f, 0f, 0f, 0f)

private fun pct(v: Float) = "${(v * 100).roundToInt()}%"

/** Правка вставленной картинки: полный редактор открывается отдельным экраном (обрезка, фильтры, цвет, рисование, текст). Здесь только быстрые действия. */
@Composable
fun ImageEditControl(state: EditorState, sel: List<Node>) {
    val n = sel.firstOrNull() ?: return
    if (n.kind != NodeKind.IMAGE) return
    var open by remember(n.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text(trOr("img_open_editor", "Открыть редактор фото")) }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = n.flipX, label = { Text(trOr("img_flip_x", "Отразить по горизонтали")) }, onClick = { state.updateSelected("imfx") { it.copy(flipX = !it.flipX) } })
            FilterChip(selected = n.flipY, label = { Text(trOr("img_flip_y", "Отразить по вертикали")) }, onClick = { state.updateSelected("imfy") { it.copy(flipY = !it.flipY) } })
            FilterChip(selected = false, label = { Text(trOr("img_rot", "Повернуть на 90")) }, onClick = {
                state.updateSelected { it.copy(rotation = ((it.rotation + 90f) % 360f)) }
            })
        }
        if (n.hasImageAdjust || n.hasCrop || n.flipX || n.flipY) {
            FilterChip(selected = false, label = { Text(trOr("img_reset", "Сбросить правки")) }, onClick = {
                state.updateSelected {
                    it.withoutCrop().copy(imgBright = 0f, imgContrast = 1f, imgSat = 1f, imgHue = 0f, imgFilter = 0, flipX = false, flipY = false)
                }
            })
        }
    }
    if (open) PhotoEditorDialog(state, n) { open = false }
}
