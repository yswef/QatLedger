package ye.qatledger.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** نمط التنقل — كل ثيم يفرض نمطاً كما في docs/themes.json */
enum class NavStyle { TOP_TABS, BOTTOM_BAR, FLOATING_DOCK, SIDE_DRAWER, ICON_RAIL }

/** ظل البطاقة: بعض الثيمات لا ظل لها، والنيومورفيزم ظل مزدوج */
sealed interface Elevation {
    data object None : Elevation
    data class Soft(val blur: Dp, val alpha: Float, val dy: Dp = 2.dp) : Elevation
    data class Neo(val lightAlpha: Float, val darkAlpha: Float) : Elevation
}

/**
 * كل ما تحتاجه الواجهة لترسم نفسها بأي من الثيمات الثمانية.
 * القيم مأخوذة حرفياً من docs/themes.json (لا اجتهاد).
 */
@Immutable
data class ThemeTokens(
    val id: String,
    val name: String,
    val navStyle: NavStyle,
    val isDark: Boolean,
    /** خلفية الشاشة: لون ثابت أو تدرّج */
    val backgroundBrush: Brush,
    val backgroundSample: Color,
    /** سطح البطاقات (rgba شبه شفاف في الثيمات الزجاجية) */
    val surface: Color,
    val surfaceSolid: Color,
    val border: Color,
    val borderWidth: Dp,
    val primary: Color,
    val secondary: Color,
    val gradient: Brush,
    val onPrimary: Color,
    val text: Color,
    val muted: Color,
    val radius: Dp,
    val smallRadius: Dp,
    val elevation: Elevation,
    val blurRadius: Dp,
    val navSurface: Color,
    val fontFamily: FontFamily,
    val usesGlass: Boolean,
    val usesNeumorphism: Boolean
) {
    /** خلفية الأزرار الأساسية */
    val accentBrush: Brush get() = Brush.linearGradient(listOf(primary, secondary))
}

val DefaultTokens: ThemeTokens = ThemePresets.all[2].tokens

val LocalThemeTokens = staticCompositionLocalOf { DefaultTokens }
