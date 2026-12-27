package github.qwenz.vexel.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Shape
import github.qwenz.vexel.ui.common.UiStyle
import github.qwenz.vexel.ui.common.adaptiveShape

/**
 * Токены стиля: размеры и правила, которые у Vexel, Material 3 и iOS разные.
 * Компонент не спрашивает «это iOS?», а берёт нужное число отсюда: `Ds.t.rowMinHeight`.
 * Новый стиль или поправка вида - только здесь.
 */
@Immutable
class DsTokens(
    /** Список настроек одной карточкой с тонкими разделителями (iOS) или отдельными плитками с узким зазором (Vexel, Material 3). */
    val joinedGroups: Boolean,
    /** Скругление внешних углов группы и стыков между плитками внутри неё. */
    val groupOuter: Dp,
    val groupInner: Dp,
    /** Зазор между плитками группы. */
    val tileGap: Dp,
    /** Минимальная высота строки и её отступы. */
    val rowMinHeight: Dp,
    val rowPadH: Dp,
    val rowPadV: Dp,
    /** Отступ слева у линии-разделителя в iOS (под текстом, а не под значком). */
    val separatorInset: Dp,
    /** Поля страницы по бокам и расстояние между группами. */
    val pageSide: Dp,
    val groupGap: Dp,
    /** Заголовок группы цветом акцента (Vexel, Material 3) или приглушённым (iOS). */
    val accentGroupTitle: Boolean,
    /** Отступ заголовка и подписи группы от края. */
    val captionPad: Dp,
    /** Шкала скруглений: всё в редакторе берёт радиус отсюда, поэтому форма следует выбранному стилю. */
    val rXs: Dp,
    val rControl: Dp,
    val rTile: Dp,
    val rCard: Dp,
    val rSheet: Dp,
    val rChip: Dp,
)

/** Шкала отступов Material 3 (8dp-сетка): Space100 = 8dp. */
object Space {
    val s25 = 2.dp; val s50 = 4.dp; val s75 = 6.dp; val s100 = 8.dp; val s125 = 10.dp; val s150 = 12.dp
    val s175 = 14.dp; val s200 = 16.dp; val s250 = 20.dp; val s300 = 24.dp; val s400 = 32.dp
    val s500 = 40.dp; val s600 = 48.dp; val s700 = 56.dp; val s800 = 64.dp
}

object Ds {
    private val vexel = DsTokens(
        joinedGroups = false, groupOuter = 24.dp, groupInner = 8.dp, tileGap = 4.dp,
        rowMinHeight = 56.dp, rowPadH = 18.dp, rowPadV = 12.dp, separatorInset = 18.dp,
        pageSide = 16.dp, groupGap = 12.dp, accentGroupTitle = true, captionPad = 20.dp,
        rXs = 8.dp, rControl = 14.dp, rTile = 18.dp, rCard = 24.dp, rSheet = 28.dp, rChip = 10.dp,
    )
    // Material 3: список настроек одной карточкой с разделителями (ListItem в Card), заголовки разделов onSurfaceVariant,
    // шкала скруглений по гайдлайнам (xs 4 / control 12 / tile 16 / card 12 / sheet 28 / chip 8), плашки 8.
    // Compact: поля страницы 16; medium+ (планшет, альбом) - 24, поэтому pageSide в SettingsPage берётся по ширине окна.
    private val md3 = DsTokens(
        joinedGroups = true, groupOuter = 12.dp, groupInner = 12.dp, tileGap = 0.dp,
        rowMinHeight = 56.dp, rowPadH = 16.dp, rowPadV = 12.dp, separatorInset = 16.dp,
        pageSide = 16.dp, groupGap = 16.dp, accentGroupTitle = false, captionPad = 16.dp,
        rXs = 4.dp, rControl = 12.dp, rTile = 16.dp, rCard = 12.dp, rSheet = 28.dp, rChip = 8.dp,
    )
    // По рекомендациям Apple: строка от 44 pt, поля 16, группа - одна карточка с разделителем, отступ разделителя 16, заголовок группы приглушённый.
    private val ios = DsTokens(
        joinedGroups = true, groupOuter = 26.dp, groupInner = 26.dp, tileGap = 0.dp,
        rowMinHeight = 44.dp, rowPadH = 16.dp, rowPadV = 11.dp, separatorInset = 16.dp,
        pageSide = 16.dp, groupGap = 20.dp, accentGroupTitle = false, captionPad = 32.dp,
        rXs = 8.dp, rControl = 12.dp, rTile = 14.dp, rCard = 22.dp, rSheet = 34.dp, rChip = 50.dp,
    )

    /** Токены текущего стиля приложения (меняются сразу после выбора стиля в настройках). */
    val t: DsTokens
        @Composable get() = if (UiStyle.ios) ios else if (UiStyle.modern) md3 else vexel

    /** Поля страницы по брейкпоинту Material 3: compact - 16dp, medium и шире - 24dp. */
    val pageMargin: Dp
        @Composable get() = if (UiStyle.modern && isWideLayout()) 24.dp else t.pageSide
}

/** Окно шире 600dp (medium breakpoint Material 3 и выше): планшет, альбомная ориентация, окно на большом экране. */
@Composable
fun isWideLayout(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600

/** Формы по шкале [DsTokens]: в iOS-стиле непрерывные углы, в остальных обычные скругления. */
object DsShape {
    val xs: Shape @Composable get() = adaptiveShape(Ds.t.rXs)
    val control: Shape @Composable get() = adaptiveShape(Ds.t.rControl)
    val tile: Shape @Composable get() = adaptiveShape(Ds.t.rTile)
    val card: Shape @Composable get() = adaptiveShape(Ds.t.rCard)
    val sheet: Shape @Composable get() = adaptiveShape(Ds.t.rSheet)
    val chip: Shape @Composable get() = adaptiveShape(Ds.t.rChip)
    /** Любой поиск: в Material 3 полная капсула (search bar), в остальных стилях 28dp. */
    val search: Shape @Composable get() = if (UiStyle.modern) androidx.compose.foundation.shape.CircleShape else adaptiveShape(28.dp)
    /** Поля ввода: в Material 3 - extra-small (4dp) по гайдлайнам Material; в остальных стилях - форма контролов. */
    val field: Shape @Composable get() = if (UiStyle.modern) androidx.compose.material3.MaterialTheme.shapes.extraSmall else adaptiveShape(Ds.t.rControl)
}
