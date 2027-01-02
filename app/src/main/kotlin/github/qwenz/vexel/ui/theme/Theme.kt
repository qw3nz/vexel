package github.qwenz.vexel.ui.theme

import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import github.qwenz.vexel.render.Fonts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Режим темы: 0 - как в системе, 1 - акцентная светлая, 2 - акцентная тёмная, 3 - AMOLED, 4 - AMOLED светлая. */
fun isDarkMode(mode: Int, system: Boolean): Boolean = when (mode) { 1, 4 -> false; 2, 3 -> true; else -> system }

/** Акцент: 0 - Vexel, 1 - динамический, 2 - свой цвет [seed]. Для AMOLED режимов (3, 4) поверхности заменяются на чистые. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QwelTheme(themeMode: Int, accent: Int, seed: Int, uiFont: String, ios: Boolean = false, mono: Boolean = false, flat: Boolean = false, clean: Boolean = false, content: @Composable () -> Unit) {
    val dark = isDarkMode(themeMode, isSystemInDarkTheme())
    val context = LocalContext.current
    // стиль интерфейса (Vexel, Material 3) акцент не меняет: по умолчанию всегда бирюза Vexel
    val m3 = clean && !ios
    val accented = when {
        accent == 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        accent == 2 -> remember(seed, dark) { schemeFromSeed(seed, dark) }
        dark -> QwelDark
        else -> QwelLight
    }
    val scheme = if (ios) iosScheme(dark, if (accent == 1 || accent == 2) accented.primary else null) else if (themeMode == 3 || themeMode == 4) amoledSurfaces(accented, dark) else accented
    val typography = remember(context, uiFont, ios, mono, clean) {
        // в стиле iOS шрифт интерфейса - Inter (SF Pro нельзя включать в приложение), если он есть в assets/fonts
        // Material 3 - всегда родной Roboto (стандартная типографика Google), выбор шрифта в настройках относится к Vexel/iOS
        val fam = if (m3) null else if (mono) androidx.compose.ui.text.font.FontFamily.Monospace else if (ios && "InterSA" in Fonts.uiFontFamilies) Fonts.uiFamily("InterSA") else if (uiFont.isEmpty()) null else Fonts.uiFamily(uiFont)
        qwelTypography(fam, plain = clean).let { if (ios) iosTypography(it) else it }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.foundation.LocalOverscrollFactory provides (if (ios) null else androidx.compose.foundation.LocalOverscrollFactory.current),
    ) {
        val shapes = if (flat) FlatShapes else if (ios) IosShapes else QwelShapes
        if (m3) {
            // Material 3 Expressive по скиллу: MaterialExpressiveTheme + MotionScheme.expressive() + стандартные
            // Shapes() и Typography() (Roboto, 15 базовых и 15 emphasized стилей) без своих подмен.
            androidx.compose.material3.MaterialExpressiveTheme(
                colorScheme = scheme, motionScheme = androidx.compose.material3.MotionScheme.expressive(),
                shapes = androidx.compose.material3.Shapes(), typography = typography, content = content,
            )
        } else {
            MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
        }
    }
}

/** Цвета интерфейса в стиле iOS: сгруппированный фон, белые и тёмно-серые карточки, системный синий. */
fun iosScheme(dark: Boolean, tint: androidx.compose.ui.graphics.Color? = null): androidx.compose.material3.ColorScheme {
    fun c(l: Long, d: Long) = androidx.compose.ui.graphics.Color(if (dark) d else l)
    val bg = c(0xFFF2F2F7, 0xFF000000); val card = c(0xFFFFFFFF, 0xFF1C1C1E)
    val fill = c(0xFFE5E5EA, 0xFF2C2C2E); val fill2 = c(0xFFD1D1D6, 0xFF3A3A3C)
    // акцент: свой цвет (динамический или выбранный) вместо системного синего; по умолчанию - синий iOS
    val blue = tint ?: c(0xFF007AFF, 0xFF0A84FF); val label = c(0xFF000000, 0xFFFFFFFF); val label2 = c(0xFF6C6C70, 0xFF98989D)
    val base = if (dark) androidx.compose.material3.darkColorScheme() else androidx.compose.material3.lightColorScheme()
    return base.copy(
        primary = blue, onPrimary = if (tint != null && tint.luminance() > 0.55f) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White,
        primaryContainer = if (tint == null) c(0xFFD6E8FF, 0xFF0A2F55) else androidx.compose.ui.graphics.lerp(card, tint, if (dark) 0.35f else 0.22f), onPrimaryContainer = blue,
        secondary = blue, onSecondary = if (tint != null && tint.luminance() > 0.55f) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White,
        secondaryContainer = fill, onSecondaryContainer = label,
        tertiary = c(0xFF34C759, 0xFF30D158), error = c(0xFFFF3B30, 0xFFFF453A),
        background = bg, onBackground = label, surface = bg, onSurface = label,
        surfaceVariant = fill, onSurfaceVariant = label2,
        surfaceContainerLowest = bg, surfaceContainerLow = card, surfaceContainer = card,
        surfaceContainerHigh = fill, surfaceContainerHighest = fill2,
        outline = c(0xFF8E8E93, 0xFF8E8E93), outlineVariant = c(0xFFC6C6C8, 0xFF38383A),
    )
}

val IosShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(26.dp),
)

val QwelShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Дополнительные токены скругления MD3 Expressive. */
object Corners {
    val LargeIncreased = RoundedCornerShape(20.dp)
    val ExtraLargeIncreased = RoundedCornerShape(32.dp)
    val ExtraExtraLarge = RoundedCornerShape(48.dp)
    val SheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}

private val base = Typography()

/**
 * Expressive-типографика: крупные заголовки плотнее и жирнее, акцентные стили - Medium/Bold.
 * [family] - шрифт интерфейса (Figtree из assets/fonts); null - системный. Кириллицу Figtree не содержит,
 * её Android автоматически дорисовывает системным шрифтом.
 */
fun qwelTypography(family: FontFamily?, plain: Boolean = false): Typography {
    val t = if (family == null) base else Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family), displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family), headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family), headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family), titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family), bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family), bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family), labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family),
    )
    // чистый Material 3: стандартная типографика без усиления жирности
    if (plain) return t
    return t.copy(
        displayMedium = t.displayMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

/**
 * Размеры текста iOS (Human Interface Guidelines, Dynamic Type "Large"): Title1 28, Title2 22, Title3 20, Headline 17 semibold,
 * Body 17, Callout 16, Subheadline 15, Footnote 13, Caption 12 и 11. Межбуквенный интервал по таблице Apple для SF Pro,
 * межстрочный около 1.3 от кегля. Гарнитуру берём из [t] (Inter, если лежит в assets), меняются только размеры и вес.
 */
fun iosTypography(t: Typography): Typography {
    fun st(base: androidx.compose.ui.text.TextStyle, size: Float, weight: FontWeight, track: Float) = base.copy(
        fontSize = size.sp, lineHeight = (size * 1.29f).sp, fontWeight = weight, letterSpacing = track.sp,
    )
    return t.copy(
        displaySmall = st(t.displaySmall, 34f, FontWeight.Bold, 0.37f),
        headlineLarge = st(t.headlineLarge, 34f, FontWeight.Bold, 0.37f),
        headlineMedium = st(t.headlineMedium, 28f, FontWeight.Bold, 0.36f),
        headlineSmall = st(t.headlineSmall, 22f, FontWeight.Bold, 0.35f),
        titleLarge = st(t.titleLarge, 20f, FontWeight.SemiBold, 0.38f),
        titleMedium = st(t.titleMedium, 17f, FontWeight.SemiBold, -0.41f),
        titleSmall = st(t.titleSmall, 15f, FontWeight.SemiBold, -0.24f),
        bodyLarge = st(t.bodyLarge, 17f, FontWeight.Normal, -0.41f),
        bodyMedium = st(t.bodyMedium, 15f, FontWeight.Normal, -0.24f),
        bodySmall = st(t.bodySmall, 13f, FontWeight.Normal, -0.08f),
        labelLarge = st(t.labelLarge, 15f, FontWeight.Medium, -0.24f),
        labelMedium = st(t.labelMedium, 12f, FontWeight.Medium, 0f),
        labelSmall = st(t.labelSmall, 11f, FontWeight.Medium, 0.07f),
    )
}

/**
 * Пружины MotionScheme из гайдлайнов Material 3:
 *  - spatial: движение, размер, форма (expressive default 0.8 / 380) - может перелетать цель;
 *  - effects: цвет, прозрачность (1.0 / 1600) - без перелёта;
 *  - legacy-кривые emphasized - для переходов экранов.
 * Учитывает системную настройку «Убрать анимации»: вместо пружины мгновенное изменение.
 */
object Motion {
    /** Системная настройка «Убрать анимации» (масштаб анимаций 0). */
    fun reduced(): Boolean = runCatching { !android.animation.ValueAnimator.areAnimatorsEnabled() }.getOrDefault(false)

    // Material 3 Expressive: spatial default 0.8 / 380; effects default 1.0 / 1600 (без перелёта).
    fun <T> spatial(): FiniteAnimationSpec<T> = if (reduced()) androidx.compose.animation.core.tween(0) else spring(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> spatialSlow(): FiniteAnimationSpec<T> = if (reduced()) androidx.compose.animation.core.tween(0) else spring(dampingRatio = 0.8f, stiffness = 200f)
    /** Standard default spatial 0.9 / 700: без заметного отскока для частых элементов. */
    fun <T> standard(): FiniteAnimationSpec<T> = if (reduced()) androidx.compose.animation.core.tween(0) else spring(dampingRatio = 0.9f, stiffness = 700f)
    /** Без отскока: для изменения высоты панелей и плавного появления (spatial с отскоком давал дёрганье). */
    fun <T> smooth(): FiniteAnimationSpec<T> = if (reduced()) androidx.compose.animation.core.tween(0) else spring(dampingRatio = 1f, stiffness = 500f)
    fun <T> effects(): FiniteAnimationSpec<T> = if (reduced()) androidx.compose.animation.core.tween(0) else spring(dampingRatio = 1f, stiffness = 1600f)

    /** Legacy easing Material 3: emphasized / emphasizedDecelerate / emphasizedAccelerate. */
    val emphasized = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val emphasizedDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val emphasizedAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    fun <T> enter(): FiniteAnimationSpec<T> = if (reduced()) androidx.compose.animation.core.tween(0) else androidx.compose.animation.core.tween(350, easing = emphasizedDecelerate)
    fun <T> exit(): FiniteAnimationSpec<T> = if (reduced()) androidx.compose.animation.core.tween(0) else androidx.compose.animation.core.tween(200, easing = emphasizedAccelerate)
}

/** Прямые углы для терминальной темы. */
val FlatShapes = Shapes(
    androidx.compose.foundation.shape.RoundedCornerShape(0.dp), androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
    androidx.compose.foundation.shape.RoundedCornerShape(0.dp), androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
    androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
)
