package github.qwenz.vexel.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

/** Акцентный стиль M3 Expressive: тот же размер, вес на ступень тяжелее (400 -> 500, 500 -> 700). */
fun TextStyle.emphasized(): TextStyle {
    val w = fontWeight?.weight ?: 400
    return copy(fontWeight = if (w <= 400) FontWeight.Medium else if (w <= 500) FontWeight.Bold else fontWeight)
}
